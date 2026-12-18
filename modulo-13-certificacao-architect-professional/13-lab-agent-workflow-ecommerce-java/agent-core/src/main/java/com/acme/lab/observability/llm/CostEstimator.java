package com.acme.lab.observability.llm;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

/** Paridade {@code lib/observability/cost.mjs}. */
@Component
public class CostEstimator {

  private final ModelCatalog modelCatalog;

  public CostEstimator(ModelCatalog modelCatalog) {
    this.modelCatalog = modelCatalog;
  }

  public TurnCost turnCost(String model, UsageSnapshot usage) {
    String pricedModel = modelCatalog.resolveModelId(model);
    JsonNode rates = pricedModel != null ? modelCatalog.modelRates(model) : null;
    if (rates == null || rates.isMissingNode()) {
      return new TurnCost(null, null, null);
    }
    long input = usage.inputTokens();
    long output = usage.outputTokens();
    long cacheRead = usage.cacheReadInputTokens();
    long cacheWrite = usage.cacheCreationInputTokens();
    long promptTokens = input + cacheRead + cacheWrite;

    String tier = "standard";
    JsonNode active = rates;
    JsonNode over = rates.path("over_threshold");
    if (!over.isMissingNode()
        && promptTokens > over.path("prompt_tokens_gt").asLong(Long.MAX_VALUE)) {
      active = over;
      tier = "over_threshold";
    }

    double cost =
        input * perTok(rate(active, "input"))
            + output * perTok(rate(active, "output"))
            + cacheRead * perTok(rate(active, "cache_read"))
            + cacheWrite * perTok(rate(active, "cache_write_5m"));
    return new TurnCost(roundUsd(cost), tier, pricedModel);
  }

  private static double rate(JsonNode node, String field) {
    return node.path(field).asDouble(0);
  }

  private static double perTok(double perMillion) {
    return perMillion / 1_000_000d;
  }

  private static double roundUsd(double v) {
    return Math.round(v * 1e8) / 1e8;
  }

  public record UsageSnapshot(
      long inputTokens,
      long outputTokens,
      long cacheReadInputTokens,
      long cacheCreationInputTokens) {}

  public record TurnCost(Double costUsd, String tier, String pricedModel) {}
}