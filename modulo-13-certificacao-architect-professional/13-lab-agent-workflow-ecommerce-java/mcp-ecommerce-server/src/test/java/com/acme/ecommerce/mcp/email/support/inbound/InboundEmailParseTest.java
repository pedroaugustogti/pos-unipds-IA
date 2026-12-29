package com.acme.ecommerce.mcp.email.support.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InboundEmailParseTest {

  /** Caso real do E2E 10002: in_reply_to saía como "<date:from:mime-version:dkim-signature;>". */
  @Test
  void extractMessageId_ignores_dkim_header_list_and_reads_folded_value() {
    String raw =
        String.join(
            "\r\n",
            "DKIM-Signature: v=1; a=rsa-sha256; d=gmail.com;",
            "        h=to:subject:message-id:date:from:mime-version:dkim-signature;",
            "        b=xyz==",
            "From: Cliente <cliente@example.com>",
            "Message-ID:",
            " <CAK47V2Aik0p7KjRSn=c==je@mail.gmail.com>",
            "Subject: Pedido 10002",
            "",
            "corpo");
    assertThat(InboundEmailParse.extractMessageId(raw))
        .isEqualTo("<CAK47V2Aik0p7KjRSn=c==je@mail.gmail.com>");
  }

  @Test
  void extractMessageId_null_when_only_in_body_or_invalid() {
    assertThat(InboundEmailParse.extractMessageId("From: a@b.com\n\nMessage-ID: <x@y.z>")).isNull();
    assertThat(InboundEmailParse.extractMessageId("Message-ID: date:from;\n\ncorpo")).isNull();
  }

  @Test
  void extractMessageId_single_line() {
    assertThat(InboundEmailParse.extractMessageId("Message-Id: abc@host.example\n\nb"))
        .isEqualTo("<abc@host.example>");
  }
}
