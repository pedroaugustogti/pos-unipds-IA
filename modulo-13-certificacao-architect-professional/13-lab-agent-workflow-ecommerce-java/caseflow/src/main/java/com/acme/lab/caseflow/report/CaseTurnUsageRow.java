package com.acme.lab.caseflow.report;

import com.acme.lab.observability.llm.LlmTurnUsage;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaseTurnUsageRow(
    int turn,
    String model,
    @JsonProperty("input_tokens") long inputTokens,
    @JsonProperty("output_tokens") long outputTokens,
    @JsonProperty("cache_read_input_tokens") long cacheReadInputTokens,
    @JsonProperty("cache_creation_input_tokens") long cacheCreationInputTokens,
    @JsonProperty("latency_ms") long latencyMs,
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @JsonProperty("tools_called")
    List<String> toolsCalled,
    @JsonProperty("cost_usd") Double costUsd,
    @JsonProperty("cost_tier") String costTier,
    @JsonProperty("priced_model") String pricedModel) {

  public static CaseTurnUsageRow from(LlmTurnUsage turn) {
    return new CaseTurnUsageRow(
        turn.turn(),
        turn.model(),
        turn.inputTokens(),
        turn.outputTokens(),
        turn.cacheReadInputTokens(),
        turn.cacheCreationInputTokens(),
        turn.latencyMs(),
        turn.toolsCalled(),
        turn.costUsd(),
        turn.costTier(),
        turn.pricedModel());
  }
}