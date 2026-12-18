package com.acme.lab.hitl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RefundPolicy(
    @JsonProperty("auto_max_cents") long autoMaxCents,
    @JsonProperty("require_human_approval_all") boolean requireHumanApprovalAll) {}