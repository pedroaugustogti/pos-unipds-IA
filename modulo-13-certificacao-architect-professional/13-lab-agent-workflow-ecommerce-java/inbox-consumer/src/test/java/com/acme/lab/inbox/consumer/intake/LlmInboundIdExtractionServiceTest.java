package com.acme.lab.inbox.consumer.intake;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.lab.inbox.intake.InboundIdExtractionRequest;
import com.acme.lab.inbox.intake.InboundIdExtractionResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class LlmInboundIdExtractionServiceTest {

  private final LlmInboundIdExtractionService parser =
      new LlmInboundIdExtractionService(null, new ObjectMapper());

  @Test
  void parsesJsonOrderId() throws Exception {
    InboundIdExtractionResult r =
        parser.parseModelJson(
            "{\"order_id\":\"1001\",\"customer_id\":null,\"notes\":\"from subject\"}");
    assertEquals("1001", r.orderId());
    assertNull(r.customerId());
  }

  @Test
  void stripsMarkdownFence() throws Exception {
    InboundIdExtractionResult r =
        parser.parseModelJson(
            """
            ```json
            {"order_id":"10001","customer_id":"CUS-9","notes":null}
            ```
            """);
    assertEquals("10001", r.orderId());
    assertEquals("CUS-9", r.customerId());
  }

  @Test
  void buildUserPromptIncludesSubjectAndFocus() {
    String prompt =
        LlmInboundIdExtractionService.buildUserPrompt(
            InboundIdExtractionRequest.of(
                "Order 1001", "Where is my package?", "Order 1001\n\nHelp", "a@b.com", null));
    assertTrue(prompt.contains("subject: Order 1001"));
    assertTrue(prompt.contains("focus_text:"));
  }
}