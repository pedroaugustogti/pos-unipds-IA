package com.acme.lab.refund.approval;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CapturedPaymentStatusTest {

  @Test
  void stripeCapturedIsCapturedPayment() {
    assertTrue(ApprovalService.CAPTURED_PAYMENT.contains("stripe_captured"));
  }

  @Test
  void stripePartiallyRefundedStillAllowsFurtherRefund() {
    assertTrue(ApprovalService.CAPTURED_PAYMENT.contains("stripe_partial_refunded"));
  }

  @Test
  void codPendingIsNotCapturedPayment() {
    assertFalse(ApprovalService.CAPTURED_PAYMENT.contains("cod_pending"));
  }
}
