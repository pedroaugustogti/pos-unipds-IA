package com.acme.lab.caseflow.report;

import com.acme.lab.caseflow.CaseRunReport;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.observability.llm.LlmTurnUsage;
import com.acme.lab.observability.llm.UsageTotals;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** Builder (GoF): monta {@link CaseReportDocument} a partir do domínio {@link CaseRunReport}. */
@Component
public class CaseReportAssembler {

  public CaseReportDocument assemble(String caseId, CaseRunReport report, boolean dryRun) {
    List<LlmTurnUsage> turns = report.turnUsage() != null ? report.turnUsage() : List.of();
    UsageTotals totals =
        report.usageTotals() != null ? report.usageTotals() : UsageTotals.fromTurns(turns);

    List<RefundWouldExecute> wouldExecute =
        report.gateEvents().stream()
            .filter(RefundGateService.GateEvent::canExecute)
            .map(RefundWouldExecute::from)
            .toList();

    double costUsd =
        totals.costUsdEstimated() != null ? totals.costUsdEstimated() : 0.0;

    List<CaseToolInvocationRow> toolsInvoked =
        report.toolInvocations().stream().map(CaseToolInvocationRow::from).toList();

    CaseReportMetrics metrics =
        new CaseReportMetrics(
            report.durationMs(),
            turns.size(),
            turns.stream().map(CaseTurnUsageRow::from).toList(),
            CaseReportUsageTotal.from(totals),
            costUsd,
            CaseReportSdkSnapshot.from(report));

    return new CaseReportDocument(
        caseId,
        Instant.now().toString(),
        report.traceId(),
        report.subtype(),
        report.stopReason(),
        LeadResultSnapshot.from(report.result()),
        RefundConfirmed.fromToolInvocations(report.toolInvocations()),
        dryRun,
        report.gateEvents().size(),
        wouldExecute,
        report.problems(),
        toolsInvoked,
        metrics);
  }
}