package com.acme.lab.caseflow.report;

import com.acme.lab.observability.llm.UsageTotals;
import com.fasterxml.jackson.annotation.JsonProperty;

public record CaseReportUsageTotal(
    @JsonProperty("input_tokens") long inputTokens,
    @JsonProperty("output_tokens") long outputTokens,
    @JsonProperty("cache_read_input_tokens") long cacheReadInputTokens,
    @JsonProperty("cache_creation_input_tokens") long cacheCreationInputTokens) {

  public static CaseReportUsageTotal from(UsageTotals totals) {
    return new CaseReportUsageTotal(
        totals.inputTokens(),
        totals.outputTokens(),
        totals.cacheReadInputTokens(),
        totals.cacheCreationInputTokens());
  }
}