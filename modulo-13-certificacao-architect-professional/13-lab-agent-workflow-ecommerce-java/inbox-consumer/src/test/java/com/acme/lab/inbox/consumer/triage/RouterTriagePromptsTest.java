package com.acme.lab.inbox.consumer.triage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.domain.triage.TriageFocus;
import com.acme.lab.inbox.domain.triage.TriageIds;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class RouterTriagePromptsTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void userJsonCompactNoDuplicateInbound() throws Exception {
    TriageBrief brief =
        new TriageBrief(
            "e1",
            new TriageFocus("initial", "e1", "Order 1001\n\nstatus?", "2026-01-01T00:00:00Z"),
            new TriageIds(
                java.util.List.of(), "1001", null, "a@b.com", null, "Order 1001"),
            null,
            null,
            "order_inquiry",
            0,
            null,
            null,
            null);
    String json = RouterTriagePrompts.userMessage(brief, objectMapper);
    assertTrue(json.contains("\"oid\":\"1001\""));
    assertTrue(json.contains("\"from\":\"a@b.com\""));
    assertTrue(json.contains("\"msg\":\"status?\""));
    assertFalse(json.contains("subj"));
    assertFalse(json.contains("inbound"));
    assertFalse(json.contains("replyIds"));
  }

  @Test
  void stripsOrderAndSubjectFromPreview() {
    assertEquals(
        "Gostaria de saber sobre o status do meu pedido.",
        RouterTriagePrompts.compactCustomerMessage(
            "Order 1001\n\nGostaria de saber sobre o status do meu pedido.",
            "Order 1001",
            "1001"));
  }

  @Test
  void keepsSubjWhenOrderIdMissing() throws Exception {
    TriageBrief brief =
        new TriageBrief(
            "e1",
            new TriageFocus("initial", "e1", "cadê meu pedido?", "2026-01-01T00:00:00Z"),
            new TriageIds(java.util.List.of(), null, null, "a@b.com", null, "Order 1001"),
            null,
            null,
            "order_inquiry",
            0,
            null,
            null,
            null);
    String json = RouterTriagePrompts.userMessage(brief, objectMapper);
    assertTrue(json.contains("\"subj\":\"Order 1001\""));
    assertFalse(json.contains("\"oid\""));
  }

  @Test
  void compactMessageNullWhenOnlyRedundantLines() {
    assertNull(
        RouterTriagePrompts.compactCustomerMessage("Order 1001\n\n", "Order 1001", "1001"));
  }
}