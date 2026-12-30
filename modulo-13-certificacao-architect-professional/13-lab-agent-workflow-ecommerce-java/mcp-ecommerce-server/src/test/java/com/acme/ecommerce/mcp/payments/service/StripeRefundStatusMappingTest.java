package com.acme.ecommerce.mcp.payments.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Status de pedido Stripe (nomes da loja) mapeia para o mesmo status interno dos pedidos sem Stripe. */
class StripeRefundStatusMappingTest {

  @Test
  void storeStripeRefundNamesMapToInternalStatuses() {
    assertEquals("partially_refunded",
        PaymentVerificationService.mapPaymentStatus("stripe_partial_refunded", List.of()));
    assertEquals("refunded", PaymentVerificationService.mapPaymentStatus("stripe_refunded", List.of()));
  }

  @Test
  void genericNamesStillMapTheSameWay() {
    assertEquals("partially_refunded", PaymentVerificationService.mapPaymentStatus("partially_refunded", List.of()));
    assertEquals("refunded", PaymentVerificationService.mapPaymentStatus("refunded", List.of()));
  }
}
