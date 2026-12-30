package com.acme.ecommerce.mcp.payments.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PaymentVerificationCodTest {

  @Test
  void codPendingIsPendingEvenWithOfflineAuthorize() {
    List<Map<String, Object>> txs = List.of(Map.<String, Object>of("action", "authorize"));

    assertThat(PaymentVerificationService.mapPaymentStatus("cod_pending", txs)).isEqualTo("pending");
    assertThat(PaymentVerificationService.mapPaymentStatus("cod_pending", List.of()))
        .isEqualTo("pending");
  }

  @Test
  void paidOrderStaysCaptured() {
    assertThat(PaymentVerificationService.mapPaymentStatus("paid", List.of())).isEqualTo("captured");
  }
}
