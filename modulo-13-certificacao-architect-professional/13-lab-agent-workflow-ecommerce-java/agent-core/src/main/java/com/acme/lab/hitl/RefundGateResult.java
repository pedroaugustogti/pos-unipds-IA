package com.acme.lab.hitl;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RefundGateResult(
    String decision,
    @JsonProperty("canExecute") boolean canExecute,
    @JsonProperty("exposure_cents") long exposureCents,
    String reason,
    @JsonProperty("reason_code") String reasonCode) {}