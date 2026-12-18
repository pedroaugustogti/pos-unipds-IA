package com.acme.lab.hitl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class RefundPolicyServiceTest {

  @Test
  void autoWithinLimit() {
    RefundPolicy policy = new RefundPolicy(10_000, false);
    RefundRequest req = new RefundRequest("ORD-1001", 5490, "defect", "BRL");
    RefundGateResult r =
        RefundPolicyService.evaluateDecision(policy, req, 0, null, Instant.now());
    assertTrue(r.canExecute());
    assertTrue(r.reasonCode().contains("auto"));
  }

  @Test
  void aboveLimitWithoutApproval() {
    RefundPolicy policy = new RefundPolicy(10_000, false);
    RefundRequest req = new RefundRequest("ORD-1005", 126_800, "defect", "BRL");
    RefundGateResult r =
        RefundPolicyService.evaluateDecision(policy, req, 0, null, Instant.now());
    assertFalse(r.canExecute());
    assertTrue(r.reasonCode().contains("approval"));
  }
}