package com.acme.lab.hitl;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RefundRequest(
    @JsonProperty("order_id") String orderId,
    @JsonProperty("amount_cents") long amountCents,
    @JsonProperty("reason_id") String reasonId,
    @JsonProperty("currency") String currency) {

  /** Normaliza {@code order_id} ({@link RefundOrderId}) e a moeda (default BRL, maiúscula). */
  public RefundRequest {
    orderId = RefundOrderId.normalize(orderId);
    // mesmo trim na aprovação (CLI) e no gate (tool), senão o hash diverge por espaço
    reasonId = reasonId == null ? null : reasonId.trim();
    if (currency == null || currency.isBlank()) {
      currency = "BRL";
    }
    currency = currency.trim().toUpperCase(java.util.Locale.ROOT);
  }
}