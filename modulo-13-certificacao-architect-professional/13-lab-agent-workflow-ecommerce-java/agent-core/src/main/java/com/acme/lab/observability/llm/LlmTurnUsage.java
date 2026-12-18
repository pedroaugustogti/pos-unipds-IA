package com.acme.lab.observability.llm;

import java.util.List;

public record LlmTurnUsage(
    int turn,
    String model,
    long inputTokens,
    long outputTokens,
    long cacheReadInputTokens,
    long cacheCreationInputTokens,
    long latencyMs,
    List<String> toolsCalled,
    Double costUsd,
    String costTier,
    String pricedModel) {

  public LlmTurnUsage {
    toolsCalled = toolsCalled != null ? List.copyOf(toolsCalled) : List.of();
  }

  public static LlmTurnUsage empty(int turn, String model, long latencyMs) {
    return new LlmTurnUsage(turn, model, 0, 0, 0, 0, latencyMs, List.of(), null, null, null);
  }
}