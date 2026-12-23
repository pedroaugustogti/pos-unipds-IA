package com.acme.ecommerce.mcp.email.support.inbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SupportReplyCorrelatorTest {

  @Test
  void replySubjectAddsPrefixWhenMissing() {
    assertEquals("Re: Pedido 10001", SupportReplyCorrelator.replySubject("Pedido 10001"));
  }

  @Test
  void replySubjectKeepsExistingRePrefix() {
    assertEquals("Re: Pedido", SupportReplyCorrelator.replySubject("Re: Pedido"));
    assertEquals("re: ok", SupportReplyCorrelator.replySubject("re: ok"));
  }

  @Test
  void syntheticMessageIdUsesEmailUuid() {
    assertTrue(
        SupportReplyCorrelator.labSyntheticMessageId("f97f1902-443a-4acc-8460-c7b7bbaaa0a5")
            .contains("@lab.inbound>"));
  }
}