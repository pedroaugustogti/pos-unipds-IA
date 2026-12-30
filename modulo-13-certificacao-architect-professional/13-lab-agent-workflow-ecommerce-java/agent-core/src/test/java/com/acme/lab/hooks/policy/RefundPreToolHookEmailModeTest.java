package com.acme.lab.hooks.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.lab.config.LabProperties;
import com.acme.lab.hitl.RefundApprovalStore;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hitl.RefundPolicyService;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.observability.CaseAuditLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Caso de e-mail: o gate de arquivo não decide o reembolso; o MCP aplica o limite e a aprovação. */
class RefundPreToolHookEmailModeTest {

  private static final String ABOVE_LIMIT =
      "{\"order_id\":\"10007\",\"claimant_email\":\"c@x\",\"amount_cents\":12490,"
          + "\"currency\":\"BRL\",\"reason_id\":\"customer_request\",\"idempotency_key\":\"k2\"}";

  private RefundApprovalStore approvals;
  private RefundPreToolHook hook;
  private ToolExecutionContext emailCase;

  @BeforeEach
  void setUp() {
    approvals = mock(RefundApprovalStore.class);
    var gate =
        new RefundGateService(mock(LabProperties.class), mock(RefundPolicyService.class), new ObjectMapper());
    hook = new RefundPreToolHook(gate, approvals, new ObjectMapper(), mock(CaseAuditLogger.class));
    emailCase = mock(ToolExecutionContext.class);
    when(emailCase.emailApprovalMode()).thenReturn(true);
    when(emailCase.emailId()).thenReturn("6dd382e6-0378-48f4-8964-171331912739");
  }

  @Test
  void emailCaseDoesNotBlockRefundAboveLimitWithFileGate() throws Exception {
    Optional<String> denial = hook.beforeCall("process_refund", ABOVE_LIMIT, emailCase);

    assertTrue(denial.isEmpty());
    verify(approvals, never()).markConsumed(any(), any());
  }

  @Test
  void emailCaseDoesNotConsumeFileApprovalAfterRefund() throws Exception {
    String result = "{\"refund_id\":\"rf-7\",\"status\":\"succeeded\",\"replayed\":false}";

    String out = hook.afterCall("process_refund", ABOVE_LIMIT, result, emailCase);

    assertEquals(result, out);
    verify(approvals, never()).markConsumed(any(), any());
  }

  @Test
  void cliCaseStillUsesFileGate() throws Exception {
    ToolExecutionContext cli = mock(ToolExecutionContext.class);
    when(cli.emailApprovalMode()).thenReturn(false);

    Optional<String> denial = hook.beforeCall("process_refund", ABOVE_LIMIT, cli);

    assertTrue(denial.isPresent());
  }
}
