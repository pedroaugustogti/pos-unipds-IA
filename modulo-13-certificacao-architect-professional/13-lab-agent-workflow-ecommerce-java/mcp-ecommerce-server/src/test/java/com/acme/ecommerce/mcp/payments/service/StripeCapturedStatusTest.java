package com.acme.ecommerce.mcp.payments.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class StripeCapturedStatusTest {

  @Test
  void stripeCapturedCountsAsCaptured() {
    assertEquals("captured", PaymentVerificationService.mapPaymentStatus("stripe_captured", List.of()));
  }

  @Test
  void codPendingIsNotCaptured() {
    assertEquals("pending", PaymentVerificationService.mapPaymentStatus("cod_pending", List.of()));
  }
}
