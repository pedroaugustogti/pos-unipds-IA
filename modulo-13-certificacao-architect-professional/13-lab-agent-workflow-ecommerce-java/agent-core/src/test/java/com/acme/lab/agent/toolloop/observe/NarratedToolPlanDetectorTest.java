package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.enums.NarratedToolPlanPattern;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


import org.junit.jupiter.api.Test;

class NarratedToolPlanDetectorTest {

  private final NarratedToolPlanDetector detector = new NarratedToolPlanDetector();

  @Test
  void detectsNarratedPlan() {
    var f =
        detector.analyze(
            "Chamada 1: lookup_order\n```json\n{}\n```");
    assertTrue(f.isSuspicious());
    assertTrue(f.mcpToolMentioned());
    assertTrue(f.patterns().contains(NarratedToolPlanPattern.STEP_LABEL));
  }

  @Test
  void plainTextWithoutToolsIsNotSuspicious() {
    assertFalse(detector.analyze("intent: order_inquiry resolved: no").isSuspicious());
  }
}