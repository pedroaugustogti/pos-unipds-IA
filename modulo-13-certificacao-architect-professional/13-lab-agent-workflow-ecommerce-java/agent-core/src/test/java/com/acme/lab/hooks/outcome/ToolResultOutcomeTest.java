package com.acme.lab.hooks.outcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToolResultOutcomeTest {

  @Test
  void detectsOkAndErrors() {
    assertTrue(ToolResultOutcome.inferOk("{\"ok\":true}"));
    assertFalse(ToolResultOutcome.inferOk("{\"ok\":false,\"error\":\"x\"}"));
    assertTrue(
        ToolResultOutcome.inferOk(
            "[{\"text\":\"{\\\"order_id\\\":\\\"10001\\\",\\\"order_number\\\":\\\"10001\\\"}\"}]"));
    assertFalse(
        ToolResultOutcome.inferOk(
            "[{\"text\":\"{\\\"error\\\":\\\"template support-delivery exige template_vars: [case_id, order_number]\\\",\\\"ok\\\":false}\"}]"));
    assertFalse(
        ToolResultOutcome.inferOk(
            "java.util.concurrent.TimeoutException: Did not observe any item or terminal signal within 20000ms"));
  }
}