package com.acme.lab.caseflow.report;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.acme.lab.caseflow.CaseRunReport;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaseReportSdkSnapshot(
    String subtype,
    @JsonProperty("stop_reason") String stopReason,
    @JsonProperty("num_turns") int numTurns,
    @JsonProperty("tool_rounds") int toolRounds) {

  public static CaseReportSdkSnapshot from(CaseRunReport report) {
    int turns = report.turnUsage() != null ? report.turnUsage().size() : 0;
    return new CaseReportSdkSnapshot(report.subtype(), report.stopReason(), turns, 0);
  }
}