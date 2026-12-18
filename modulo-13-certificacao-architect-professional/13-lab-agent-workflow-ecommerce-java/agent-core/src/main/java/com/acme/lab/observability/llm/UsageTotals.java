package com.acme.lab.observability.llm;

import java.util.List;

public record UsageTotals(
    long inputTokens,
    long outputTokens,
    long cacheReadInputTokens,
    long cacheCreationInputTokens,
    Double costUsdEstimated) {

  public static UsageTotals fromTurns(List<LlmTurnUsage> turns) {
    long in = 0;
    long out = 0;
    long cacheRead = 0;
    long cacheCreate = 0;
    double costSum = 0;
    int pricedTurns = 0;
    for (LlmTurnUsage t : turns) {
      in += t.inputTokens();
      out += t.outputTokens();
      cacheRead += t.cacheReadInputTokens();
      cacheCreate += t.cacheCreationInputTokens();
      if (t.costUsd() != null) {
        costSum += t.costUsd();
        pricedTurns++;
      }
    }
    Double totalCost = pricedTurns > 0 ? roundUsd(costSum) : null;
    return new UsageTotals(in, out, cacheRead, cacheCreate, totalCost);
  }

  private static double roundUsd(double v) {
    return Math.round(v * 1e8) / 1e8;
  }
}