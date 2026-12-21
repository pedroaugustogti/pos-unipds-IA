package com.acme.lab.caseflow.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.acme.lab.caseflow.CaseRunReport;
import com.acme.lab.caseflow.LeadResult;
import com.acme.lab.caseflow.dto.LeadOutcome;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hooks.model.ToolInvocationRecord;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class CaseReportAssemblerTest {

  private final CaseReportAssembler assembler = new CaseReportAssembler();

  @Test
  void buildsRefundWouldExecuteFromGateEvents() {
    LeadResult lead =
        new LeadResult(LeadOutcome.auto_refund, "10001", "rf-1", 1990L, true);
    RefundGateService.GateEvent event =
        new RefundGateService.GateEvent("10001", 1990, true, "customer_request");
    CaseRunReport report =
        new CaseRunReport(
            Path.of("x.eml"),
            lead,
            "{}",
            "success",
            "end_turn",
            List.of(event),
            List.of(),
            1200L,
            "trace-1",
            List.of(),
            null,
            List.of(
                new ToolInvocationRecord("mcp__ecommerce__lookup_order", true, "{}", "{\"ok\":true}")));

    CaseReportDocument doc = assembler.assemble("10001-r1.eml", report, true);

    assertEquals("10001-r1.eml", doc.caseId());
    assertEquals(1, doc.refundAttempts());
    assertEquals(1, doc.refundsWouldExecute().size());
    assertEquals("10001", doc.refundsWouldExecute().get(0).orderId());
    assertNotNull(doc.result());
    assertEquals("auto_refund", doc.result().outcome());
    assertEquals(1, doc.toolsInvoked().size());
    assertEquals("lookup_order", doc.toolsInvoked().get(0).name());
  }
}