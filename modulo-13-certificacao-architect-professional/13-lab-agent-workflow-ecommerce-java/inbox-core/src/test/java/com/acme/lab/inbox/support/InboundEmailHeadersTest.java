package com.acme.lab.inbox.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InboundEmailHeadersTest {

  /** Caso real do E2E 10002: "message-id:" dentro do h= do DKIM vinha antes do header real. */
  private static final String GMAIL_LIKE =
      String.join(
          "\r\n",
          "DKIM-Signature: v=1; a=rsa-sha256; c=relaxed/relaxed; d=gmail.com; s=20230601;",
          "        h=to:subject:message-id:date:from:mime-version:dkim-signature;",
          "        bh=abc=; b=xyz==",
          "MIME-Version: 1.0",
          "From: Cliente <cliente@example.com>",
          "Date: Mon, 28 Dec 2026 19:29:10 -0300",
          "Message-ID:",
          " <CAK47V2Aik0p7KjRSn=c==je@mail.gmail.com>",
          "Subject: Pedido 10002",
          "",
          "Corpo com Message-ID: <falso@body.example> no texto");

  @Test
  void extractMessageId_ignores_dkim_header_list_and_reads_folded_value() {
    assertThat(InboundEmailHeaders.extractMessageId(GMAIL_LIKE))
        .isEqualTo("<CAK47V2Aik0p7KjRSn=c==je@mail.gmail.com>");
  }

  @Test
  void extractMessageId_single_line_and_case_insensitive() {
    String raw = "From: a@b.com\nMessage-Id: <abc@host.example>\nSubject: x\n\nbody";
    assertThat(InboundEmailHeaders.extractMessageId(raw)).isEqualTo("<abc@host.example>");
  }

  @Test
  void extractMessageId_null_when_missing_or_not_an_id() {
    assertThat(InboundEmailHeaders.extractMessageId("From: a@b.com\n\nMessage-ID: <x@y.z>"))
        .isNull();
    assertThat(InboundEmailHeaders.extractMessageId("Message-ID: date:from:mime-version;\n\nb"))
        .isNull();
  }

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