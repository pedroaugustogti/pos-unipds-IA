package com.acme.lab.hooks.policy;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProcessRefundToolInput(
    @JsonProperty("order_id") String orderId,
    @JsonProperty("amount_cents") Long amountCents,
    @JsonProperty("reason_code") String reasonCode) {}