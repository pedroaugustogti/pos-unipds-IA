package com.acme.lab.agent;

import com.acme.lab.observability.CaseAuditLogger;
import com.acme.lab.observability.llm.CostEstimator;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.TurnUsageCollector;
import com.acme.lab.observability.llm.UsageTotals;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
public class ToolLoopEngine {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopEngine.class);

  private final ChatModel chatModel;
  private final ToolCallingManager toolCallingManager;
  private final CaseAuditLogger caseAuditLogger;
  private final ObjectMapper objectMapper;
  private final CostEstimator costEstimator;

  public ToolLoopEngine(
      ChatModel chatModel,
      ToolCallingManager toolCallingManager,
      CaseAuditLogger caseAuditLogger,
      ObjectMapper objectMapper,
      CostEstimator costEstimator) {
    this.chatModel = chatModel;
    this.toolCallingManager = toolCallingManager;
    this.caseAuditLogger = caseAuditLogger;
    this.objectMapper = objectMapper;
    this.costEstimator = costEstimator;
  }

  public LoopResult run(ToolLoopRequest request) {
    List<String> problems = new ArrayList<>();
    int maxTurns = Math.max(1, request.maxTurns());
    int toolRounds = 0;
    String channel = request.channel() != null ? request.channel() : "tool_loop";

    ToolCallback[] tools = request.tools() != null ? request.tools() : new ToolCallback[0];
    List<ToolCallback> toolList = tools.length == 0 ? List.of() : Arrays.asList(tools);
    ToolCallingChatOptions chatOptions =
        ToolCallingChatOptions.builder().toolCallbacks(toolList).build();

    List<Message> initial = new ArrayList<>();
    if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
      initial.add(new SystemMessage(request.systemPrompt()));
    }
    initial.add(new UserMessage(request.userPrompt()));
    Prompt prompt = new Prompt(initial, chatOptions);

    List<LlmTurnUsage> turnUsage = new ArrayList<>();
    int llmTurn = 0;

    long t0First = System.currentTimeMillis();
    ChatResponse response = chatModel.call(prompt);
    llmTurn++;
    LlmTurnUsage firstTurn = recordTurn(llmTurn, response, System.currentTimeMillis() - t0First);
    turnUsage.add(firstTurn);
    auditLlmTurn(channel, firstTurn);

    while (response != null && response.hasToolCalls()) {
      toolRounds++;
      if (toolRounds > maxTurns) {
        problems.add("max_tool_turns exceeded: " + maxTurns);
        log.warn("{}_max_turns rounds={}", channel, toolRounds);
        break;
      }
      long t0 = System.currentTimeMillis();
      logToolCalls(response, toolRounds, channel);

      ToolExecutionResult result = toolCallingManager.executeToolCalls(prompt, response);
      if (result.returnDirect()) {
        caseAuditLogger.caseEnd(
            Map.of("phase", "tool_return_direct", "turn", toolRounds, "channel", channel));
        break;
      }

      List<Message> history = result.conversationHistory();
      history =
          ToolConversationIntegrity.ensureHistoryIntegrity(
              history, problems, toolRounds, caseAuditLogger);
      history = compactHistory(history, toolRounds, request);
      prompt = new Prompt(history, chatOptions);
      response = chatModel.call(prompt);
      llmTurn++;
      LlmTurnUsage row = recordTurn(llmTurn, response, System.currentTimeMillis() - t0);
      turnUsage.add(row);
      auditLlmTurn(channel, row);

      log.info(
          "{}_tool_round turn={} durationMs={} historyMessages={}",
          channel,
          toolRounds,
          row.latencyMs(),
          history.size());
    }

    String finalText = extractFinalText(response, prompt);
    String subtype =
        problems.stream().anyMatch(p -> p.startsWith("max_tool_turns"))
            ? "max_turns"
            : historyProblems(problems) ? "history_integrity" : "success";
    UsageTotals totals = UsageTotals.fromTurns(turnUsage);
    String stopReason = problems.isEmpty() ? "end_turn" : problems.get(0);
    return new LoopResult(finalText, subtype, stopReason, toolRounds, problems, turnUsage, totals);
  }

  private LlmTurnUsage recordTurn(int turn, ChatResponse response, long latencyMs) {
    TurnUsageCollector.TokenCounts tokens = TurnUsageCollector.extractTokens(response);
    String model = TurnUsageCollector.resolveModel(response);
    CostEstimator.UsageSnapshot snap =
        new CostEstimator.UsageSnapshot(
            tokens.input(),
            tokens.output(),
            tokens.cacheRead(),
            tokens.cacheCreation());
    CostEstimator.TurnCost priced = costEstimator.turnCost(model, snap);
    return TurnUsageCollector.fromResponse(turn, response, latencyMs, priced);
  }

  private void auditLlmTurn(String channel, LlmTurnUsage row) {
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("phase", "llm.turn");
    attrs.put("channel", channel);
    attrs.put("turn", row.turn());
    attrs.put("model", row.model());
    attrs.put("input_tokens", row.inputTokens());
    attrs.put("output_tokens", row.outputTokens());
    attrs.put("cache_read_input_tokens", row.cacheReadInputTokens());
    attrs.put("cache_creation_input_tokens", row.cacheCreationInputTokens());
    attrs.put("latency_ms", row.latencyMs());
    if (!row.toolsCalled().isEmpty()) {
      attrs.put("tools_called", row.toolsCalled());
    }
    if (row.costUsd() != null) {
      attrs.put("cost_usd", row.costUsd());
      attrs.put("cost_tier", row.costTier());
      attrs.put("priced_model", row.pricedModel());
    }
    caseAuditLogger.caseEnd(attrs);
  }

  private List<Message> compactHistory(List<Message> history, int turn, ToolLoopRequest request) {
    LeadHistoryCompactor.CompactResult compact =
        LeadHistoryCompactor.compact(
            history,
            turn,
            request.compactToolResultMaxChars(),
            request.historyRollupEnabled(),
            objectMapper);
    if (!compact.rollupSummary().isBlank()) {
      caseAuditLogger.caseEnd(
          Map.of(
              "phase",
              "context_rollup",
              "channel",
              request.channel(),
              "turn",
              turn,
              "truncatedToolResults",
              compact.truncatedToolResults(),
              "rollupChars",
              compact.rollupSummary().length()));
    } else if (compact.truncatedToolResults() > 0) {
      caseAuditLogger.caseEnd(
          Map.of(
              "phase",
              "tool_result_truncated",
              "channel",
              request.channel(),
              "turn",
              turn,
              "count",
              compact.truncatedToolResults()));
    }
    return compact.messages();
  }

  private void logToolCalls(ChatResponse response, int turn, String channel) {
    if (response == null
        || response.getResult() == null
        || response.getResult().getOutput() == null) {
      return;
    }
    AssistantMessage out = response.getResult().getOutput();
    if (!out.hasToolCalls()) {
      return;
    }
    List<String> ids = out.getToolCalls().stream().map(AssistantMessage.ToolCall::id).toList();
    log.info("{}_tool_calls turn={} ids={}", channel, turn, ids);
    caseAuditLogger.caseEnd(
        Map.of("phase", "tool_use", "channel", channel, "turn", turn, "toolCallIds", ids));
  }

  private static boolean historyProblems(List<String> problems) {
    return problems.stream().anyMatch(p -> p.startsWith("history_turn_"));
  }

  private static String extractFinalText(ChatResponse response, Prompt prompt) {
    if (response != null && response.getResult() != null && response.getResult().getOutput() != null) {
      String text = response.getResult().getOutput().getText();
      if (text != null && !text.isBlank()) {
        return text;
      }
    }
    for (int i = prompt.getInstructions().size() - 1; i >= 0; i--) {
      Message m = prompt.getInstructions().get(i);
      if (m instanceof AssistantMessage am) {
        String text = am.getText();
        if (text != null && !text.isBlank()) {
          return text;
        }
      }
    }
    return "";
  }

  public record LoopResult(
      String finalText,
      String subtype,
      String stopReason,
      int toolRounds,
      List<String> problems,
      List<LlmTurnUsage> turnUsage,
      UsageTotals usageTotals) {}
}