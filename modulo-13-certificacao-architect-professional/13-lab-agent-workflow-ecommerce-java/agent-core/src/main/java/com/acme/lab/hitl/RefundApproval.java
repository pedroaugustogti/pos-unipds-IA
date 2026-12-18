package com.acme.lab.hitl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RefundApproval(
    @JsonProperty("approved") Boolean approved,
    @JsonProperty("args_hash") String argsHash,
    @JsonProperty("expires_at") String expiresAt,
    @JsonProperty("consumed_at") String consumedAt,
    @JsonProperty("invalid") Boolean invalid) {

  public boolean validFor(Instant now) {
    if (Boolean.TRUE.equals(invalid)) {
      return false;
    }
    if (!Boolean.TRUE.equals(approved)) {
      return false;
    }
    if (consumedAt != null && !consumedAt.isBlank()) {
      return false;
    }
    if (expiresAt == null || expiresAt.isBlank()) {
      return false;
    }
    return Instant.parse(expiresAt).isAfter(now);
  }
}