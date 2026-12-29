package com.acme.lab.hooks.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.lab.config.LabProperties;
import com.acme.lab.hitl.RefundApprovalStore;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hitl.RefundPolicyService;
import com.acme.lab.hitl.RefundRequest;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.observability.CaseAuditLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RefundPreToolHookTest {

  private static final String INPUT =
      "{\"order_id\":\"10003\",\"claimant_email\":\"c@x\",\"amount_cents\":12490,"
          + "\"currency\":\"BRL\",\"reason_id\":\"defect\",\"idempotency_key\":\"k1\"}";

  private RefundApprovalStore approvals;
  private CaseAuditLogger audit;
  private RefundPreToolHook hook;
  private final ToolExecutionContext context = mock(ToolExecutionContext.class);

  @BeforeEach
  void setUp() {
    approvals = mock(RefundApprovalStore.class);
    audit = mock(CaseAuditLogger.class);
    var gate =
        new RefundGateService(mock(LabProperties.class), mock(RefundPolicyService.class), new ObjectMapper());
    hook = new RefundPreToolHook(gate, approvals, new ObjectMapper(), audit);
  }

  @Test
  void succeededRefundConsumesTheApproval() throws Exception {
    String result = "{\"refund_id\":\"rf-1\",\"status\":\"succeeded\",\"replayed\":false}";

    hook.afterCall("process_refund", INPUT, result, context);

    verify(approvals)
        .markConsumed(
            argThat(r -> r.orderId().equals("10003") && r.amountCents() == 12_490 && r.reasonId().equals("defect")),
            eq("rf-1"));
  }

  @Test
  void mcpTextContentIsUnwrapped() throws Exception {
    String result =
        "[{\"type\":\"text\",\"text\":\"{\\\"refund_id\\\":\\\"rf-9\\\",\\\"status\\\":\\\"succeeded\\\"}\"}]";

    hook.afterCall("mcp__ecommerce__process_refund", INPUT, result, context);

    verify(approvals).markConsumed(any(RefundRequest.class), eq("rf-9"));
  }

  @Test
  void failedOrReplayedRefundDoesNotConsume() throws Exception {
    hook.afterCall("process_refund", INPUT, "{\"ok\":false,\"error\":\"hitl_required\"}", context);
    hook.afterCall(
        "process_refund", INPUT, "{\"refund_id\":\"rf-1\",\"status\":\"succeeded\",\"replayed\":true}", context);

    verify(approvals, never()).markConsumed(any(), anyString());
  }

  @Test
  void aboveLimitWithoutApprovalIsDeniedWithExactApprovalArgs() {
    RefundPolicyService policy = mock(RefundPolicyService.class);
    when(policy.evaluate(any(RefundRequest.class)))
        .thenReturn(new com.acme.lab.hitl.RefundGateResult("deny", false, 12_490, "acima do limite", "approval_missing"));
    var deniedHook =
        new RefundPreToolHook(
            new RefundGateService(mock(LabProperties.class), policy, new ObjectMapper()),
            approvals,
            new ObjectMapper(),
            audit);

    var denial = deniedHook.beforeCall("process_refund", INPUT, context);

    assertThat(denial).isPresent();
    assertThat(denial.get()).contains("\"ok\":false").contains("--amount 12490").contains("--reason defect");
  }

  @Test
  void invalidArgsAreDeniedBeforeReachingTheTool() {
    var denial = hook.beforeCall("process_refund", "{\"order_id\":\"10003\",\"amount_cents\":124.9}", context);

    assertThat(denial).isPresent();
    assertThat(denial.get()).contains("\"ok\":false");
  }

  @Test
  void auditUsesTheSameReasonAndCurrencyAsTheDecision() {
    when(context.gateEvents()).thenReturn(null);

    hook.beforeCall("process_refund", INPUT, context);

    // antes: audit lia reason_code (campo inexistente) e gravava sempre customer_request/BRL
    verify(audit)
        .policyGate(
            eq("process_refund"),
            argThat(r -> r.reasonId().equals("defect") && r.currency().equals("BRL")),
            any());
  }
}
