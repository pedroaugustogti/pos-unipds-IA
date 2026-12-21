package com.acme.lab.caseflow;

import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import java.nio.file.Path;
import java.util.List;

public record CaseRunReport(
    Path emlPath,
    LeadResult result,
    String rawAssistantText,
    String subtype,
    String stopReason,
    List<RefundGateService.GateEvent> gateEvents,
    List<String> problems,
    long durationMs,
    String traceId,
    List<LlmTurnUsage> turnUsage,
    UsageTotals usageTotals,
    List<ToolInvocationRecord> toolInvocations) {

  public CaseRunReport {
    toolInvocations = toolInvocations != null ? toolInvocations : List.of();
  }

  public boolean successful() {
    return result != null && problems.isEmpty();
  }
}