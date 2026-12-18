package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LeadCaseSnapshot(
    String outcome,
    @JsonProperty("order_id") String orderId,
    @JsonProperty("refund_id") String refundId,
    @JsonProperty("amount_cents") Long amountCents,
    @JsonProperty("reply_drafted") boolean replyDrafted) {}