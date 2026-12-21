package com.acme.lab.inbox.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InboundEmailHeadersTest {

  @Test
  void extractSubject_topLevel_only() {
    String raw =
        """
        Received: by mx
        Subject: Order 1002
        From: Pedro <p@example.com>
        Content-Type: text/plain

        Gostaria de saber pedido 1002.

        Subject: Date:From:from:reply-to:cc:resent-date:resent-from:resent-to
        """;
    assertThat(InboundEmailHeaders.extractSubject(raw)).isEqualTo("Order 1002");
  }

  @Test
  void isPlausibleSubject_rejects_header_rollups() {
    assertThat(
            InboundEmailHeaders.isPlausibleSubject(
                "Date:From:from:reply-to:cc:resent-date:resent-from:resent-to"))
        .isFalse();
    assertThat(InboundEmailHeaders.isPlausibleSubject("Order 1002")).isTrue();
  }
}