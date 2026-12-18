package com.acme.lab.caseflow.report;

import com.acme.lab.hitl.RefundGateService;
import com.fasterxml.jackson.annotation.JsonProperty;

public record RefundWouldExecute(
    @JsonProperty("order_id") String orderId,
    @JsonProperty("amount_cents") long amountCents,
    @JsonProperty("reason_code") String reasonCode) {

  public static RefundWouldExecute from(RefundGateService.GateEvent event) {
    return new RefundWouldExecute(event.orderId(), event.amountCents(), event.reasonCode());
  }
}