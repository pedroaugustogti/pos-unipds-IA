package com.acme.lab.hooks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToolResultOutcomeTest {

  @Test
  void detectsOkAndErrors() {
    assertTrue(ToolResultOutcome.inferOk("{\"ok\":true}"));
    assertFalse(ToolResultOutcome.inferOk("{\"ok\":false,\"error\":\"x\"}"));
    assertEquals(null, ToolResultOutcome.inferOk("opaque"));
  }
}