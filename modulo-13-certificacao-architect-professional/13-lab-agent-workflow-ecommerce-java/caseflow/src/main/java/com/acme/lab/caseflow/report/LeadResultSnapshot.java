package com.acme.lab.caseflow.report;

import com.acme.lab.caseflow.LeadResult;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LeadResultSnapshot(
    String outcome,
    @JsonProperty("order_id") String orderId,
    @JsonProperty("refund_id") String refundId,
    @JsonProperty("amount_cents") Long amountCents,
    @JsonProperty("reply_drafted") boolean replyDrafted) {

  public static LeadResultSnapshot from(LeadResult result) {
    if (result == null) {
      return null;
    }
    return new LeadResultSnapshot(
        result.outcome().name(),
        result.orderId(),
        result.refundId(),
        result.amountCents(),
        result.replyDrafted());
  }
}