package com.acme.lab.inbox.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TriageResolutionPolicyTest {

  @Test
  void routerRefundAnsweredWaitsForHumanInsteadOfResolving() {
    assertThat(TriageResolutionPolicy.forRouter("refund", true))
        .isEqualTo(TriageAttendanceResolution.AWAITING_APPROVAL);
    assertThat(TriageResolutionPolicy.forRouter("refund", false))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
  }

  @Test
  void routerOtherIntentsResolveOnlyWithEmailSent() {
    assertThat(TriageResolutionPolicy.forRouter("order_inquiry", true))
        .isEqualTo(TriageAttendanceResolution.RESOLVED);
    assertThat(TriageResolutionPolicy.forRouter("order_inquiry", false))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
  }

  @Test
  void leadHitlPendingWaitsForApproval() {
    assertThat(TriageResolutionPolicy.forLead("hitl_pending", true, null))
        .isEqualTo(TriageAttendanceResolution.AWAITING_APPROVAL);
  }

  @Test
  void leadAutoRefundResolvesOnlyWithRefundId() {
    assertThat(TriageResolutionPolicy.forLead("auto_refund", true, "rf-1"))
        .isEqualTo(TriageAttendanceResolution.RESOLVED);
    assertThat(TriageResolutionPolicy.forLead("auto_refund", true, null))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
  }

  @Test
  void leadRefundWithoutExecutedRefundNeverResolves() {
    // pedido sem pagamento capturado (ex.: COD pendente): lead responde, mas sem refund executado
    assertThat(TriageResolutionPolicy.forLead("no_refund", true, null, true))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
    assertThat(TriageResolutionPolicy.forLead("needs_info", true, null, true))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
    assertThat(TriageResolutionPolicy.forLead("denied", true, null, true))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
    // refund executado fecha; acima do limiar continua aguardando aprovação
    assertThat(TriageResolutionPolicy.forLead("auto_refund", true, "rf-1", true))
        .isEqualTo(TriageAttendanceResolution.RESOLVED);
    assertThat(TriageResolutionPolicy.forLead("hitl_pending", true, null, true))
        .isEqualTo(TriageAttendanceResolution.AWAITING_APPROVAL);
  }

  @Test
  void leadNonRefundDenialStillResolvesAsBefore() {
    // a regra de reembolso não muda casos que não são de reembolso
    assertThat(TriageResolutionPolicy.forLead("denied", true, null, false))
        .isEqualTo(TriageAttendanceResolution.RESOLVED);
  }

  @Test
  void leadNeedsInfoOrNoReplyStaysInProcess() {
    assertThat(TriageResolutionPolicy.forLead("needs_info", true, null))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
    assertThat(TriageResolutionPolicy.forLead("no_refund", false, null))
        .isEqualTo(TriageAttendanceResolution.IN_PROCESS);
    assertThat(TriageResolutionPolicy.forLead("denied", true, null))
        .isEqualTo(TriageAttendanceResolution.RESOLVED);
  }

  @Test
  void awaitingApprovalIsNotTerminalAndCanBeResumed() {
    EmailAttendanceStatus awaiting = TriageAttendanceResolution.AWAITING_APPROVAL.toAttendanceStatus();

    assertThat(awaiting).isEqualTo(EmailAttendanceStatus.AWAITING_APPROVAL);
    assertThat(EmailAttendanceStateMachine.isTerminal(awaiting)).isFalse();
    assertThat(EmailAttendanceStateMachine.onConsumeStarted(awaiting))
        .isEqualTo(EmailAttendanceStatus.IN_PROCESS);
    // RESOLVED continua terminal
    assertThatThrownBy(() -> EmailAttendanceStateMachine.onConsumeStarted(EmailAttendanceStatus.RESOLVED))
        .isInstanceOf(IllegalStateException.class);
  }
}
