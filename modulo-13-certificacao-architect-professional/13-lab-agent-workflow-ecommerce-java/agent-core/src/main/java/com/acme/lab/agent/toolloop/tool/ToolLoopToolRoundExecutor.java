package com.acme.lab.agent.toolloop.tool;

import com.acme.lab.agent.toolloop.enums.ToolLoopProblemKind;
import com.acme.lab.agent.toolloop.llm.ToolLoopLlmCaller;
import com.acme.lab.agent.toolloop.observe.ToolLoopTurnAuditor;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.agent.ToolLoopRequest;
import com.acme.lab.observability.llm.LlmTurnUsage;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopToolRoundExecutor {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopToolRoundExecutor.class);

  private final ToolCallingManager toolCallingManager;
  private final ToolLoopToolCallLogger toolCallLogger;
  private final ToolLoopHistoryProcessor historyProcessor;
  private final ToolLoopTurnAuditor turnAuditor;
  private final ToolLoopLlmCaller llmCaller;
  private final ToolLoopToolExecutionLogger toolExecutionLogger;

  public ToolLoopToolRoundExecutor(
      ToolCallingManager toolCallingManager,
      ToolLoopToolCallLogger toolCallLogger,
      ToolLoopHistoryProcessor historyProcessor,
      ToolLoopTurnAuditor turnAuditor,
      ToolLoopLlmCaller llmCaller,
      ToolLoopToolExecutionLogger toolExecutionLogger) {
    this.toolCallingManager = toolCallingManager;
    this.toolCallLogger = toolCallLogger;
    this.historyProcessor = historyProcessor;
    this.turnAuditor = turnAuditor;
    this.llmCaller = llmCaller;
    this.toolExecutionLogger = toolExecutionLogger;
  }

  /**
   * @return {@code false} se o loop deve parar (max turns, returnDirect)
   */
  public boolean executeRound(
      ToolLoopRunState state,
      ToolLoopRequest request,
      Function<ToolLoopRunState, ToolCallingChatOptions> optionsForNextTurn) {
    int round = state.incrementToolRound();
    if (round > state.maxToolRounds()) {
      state.problems().add(ToolLoopProblemKind.MAX_TOOL_TURNS.maxTurnsExceeded(state.maxToolRounds()));
      log.warn("{}_max_turns rounds={}", state.channel(), round);
      return false;
    }

    ChatResponse response = state.response();
    toolCallLogger.logRound(response, round, state.channel());

    ToolExecutionResult execution = toolCallingManager.executeToolCalls(state.prompt(), response);
    toolExecutionLogger.logToolRoundResults(state, round, execution.conversationHistory());
    if (execution.returnDirect()) {
      turnAuditor.toolReturnDirect(state.channel(), round);
      state.markReturnDirect();
      state.flow().add("toolRound#" + round + " returnDirect");
      return false;
    }

    List<Message> history =
        historyProcessor.afterToolExecution(
            execution.conversationHistory(), state.problems(), round, request);
    // Decidido depois da execução da rodada: o próximo turno vê o resultado das tools.
    state.prompt(new Prompt(history, optionsForNextTurn.apply(state)));

    LlmTurnUsage row = llmCaller.callAndAudit(state);
    log.info(
        "{}_tool_round turn={} durationMs={} historyMessages={}",
        state.channel(),
        round,
        row.latencyMs(),
        history.size());
    return true;
  }
}