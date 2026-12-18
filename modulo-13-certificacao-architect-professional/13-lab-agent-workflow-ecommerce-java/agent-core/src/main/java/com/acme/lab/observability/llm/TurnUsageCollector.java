package com.acme.lab.observability.llm;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

public final class TurnUsageCollector {

  private TurnUsageCollector() {}

  public static LlmTurnUsage fromResponse(
      int turn, ChatResponse response, long latencyMs, CostEstimator.TurnCost cost) {
    String model = resolveModel(response);
    TokenCounts tokens = extractTokens(response);
    List<String> tools = toolNames(response);
    if (cost != null) {
      return new LlmTurnUsage(
          turn,
          model,
          tokens.input(),
          tokens.output(),
          tokens.cacheRead(),
          tokens.cacheCreation(),
          latencyMs,
          tools,
          cost.costUsd(),
          cost.tier(),
          cost.pricedModel());
    }
    return new LlmTurnUsage(
        turn,
        model,
        tokens.input(),
        tokens.output(),
        tokens.cacheRead(),
        tokens.cacheCreation(),
        latencyMs,
        tools,
        null,
        null,
        null);
  }

  public static String resolveModel(ChatResponse response) {
    if (response != null && response.getMetadata() != null) {
      String model = response.getMetadata().getModel();
      if (model != null && !model.isBlank()) {
        return model;
      }
    }
    return "unknown";
  }

  public static TokenCounts extractTokens(ChatResponse response) {
    if (response == null || response.getMetadata() == null) {
      return TokenCounts.ZERO;
    }
    Usage usage = response.getMetadata().getUsage();
    if (usage == null || usage.getPromptTokens() == null && usage.getCompletionTokens() == null) {
      return TokenCounts.ZERO;
    }
    long input = longVal(usage.getPromptTokens());
    long output = longVal(usage.getCompletionTokens());
    long cacheRead = longVal(usage.getCacheReadInputTokens());
    long cacheWrite = longVal(usage.getCacheWriteInputTokens());
    return new TokenCounts(input, output, cacheRead, cacheWrite);
  }

  private static List<String> toolNames(ChatResponse response) {
    if (response == null) {
      return List.of();
    }
    Generation gen = response.getResult();
    if (gen == null || gen.getOutput() == null) {
      return List.of();
    }
    if (!(gen.getOutput() instanceof AssistantMessage am) || !am.hasToolCalls()) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    for (AssistantMessage.ToolCall tc : am.getToolCalls()) {
      names.add(tc.name());
    }
    return names;
  }

  private static long longVal(Number n) {
    return n != null ? n.longValue() : 0L;
  }

  public record TokenCounts(long input, long output, long cacheRead, long cacheCreation) {
    static final TokenCounts ZERO = new TokenCounts(0, 0, 0, 0);
  }
}