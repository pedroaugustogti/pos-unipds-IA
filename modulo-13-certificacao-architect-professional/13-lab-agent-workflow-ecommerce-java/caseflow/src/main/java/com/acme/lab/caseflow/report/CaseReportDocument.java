package com.acme.lab.caseflow.report;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** JSON persistido em {@code acme.lab.cases-output-dir} ({@code data-dir}/cases). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaseReportDocument(
    @JsonProperty("case") String caseId,
    String at,
    @JsonProperty("trace_id") String traceId,
    String subtype,
    @JsonProperty("stop_reason") String stopReason,
    LeadResultSnapshot result,
    @JsonProperty("refunds_confirmed") List<RefundConfirmed> refundsConfirmed,
    @JsonProperty("dry_run") boolean dryRun,
    @JsonProperty("refund_attempts") int refundAttempts,
    @JsonProperty("refunds_would_execute") List<RefundWouldExecute> refundsWouldExecute,
    List<String> problems,
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @JsonProperty("tools_invoked")
    List<CaseToolInvocationRow> toolsInvoked,
    CaseReportMetrics metrics) {}