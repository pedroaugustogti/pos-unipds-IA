package com.acme.lab.caseflow.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record CaseReportMetrics(
    @JsonProperty("duration_ms") long durationMs,
    int turns,
    @JsonProperty("turn_usage") List<CaseTurnUsageRow> turnUsage,
    @JsonProperty("usage_total") CaseReportUsageTotal usageTotal,
    @JsonProperty("cost_usd_estimated") double costUsdEstimated,
    CaseReportSdkSnapshot sdk) {}