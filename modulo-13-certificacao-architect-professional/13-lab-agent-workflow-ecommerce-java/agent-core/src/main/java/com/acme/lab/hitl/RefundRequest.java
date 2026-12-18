package com.acme.lab.hitl;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RefundRequest(
    @JsonProperty("order_id") String orderId,
    @JsonProperty("amount_cents") long amountCents,
    @JsonProperty("reason_id") String reasonId,
    @JsonProperty("currency") String currency) {

  public RefundRequest {
    if (currency == null || currency.isBlank()) {
      currency = "BRL";
    }
  }
}