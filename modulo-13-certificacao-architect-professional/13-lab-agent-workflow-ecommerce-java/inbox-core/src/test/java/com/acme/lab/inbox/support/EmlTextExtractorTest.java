package com.acme.lab.inbox.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmlTextExtractorTest {

  @Test
  void extractBody_plainMultipart() {
    String raw =
        """
        Received: by cloudflare
        From: Pedro Augusto <pedro@example.com>
        Subject: Teste Order 1
        Content-Type: text/plain; charset=UTF-8
        Content-Transfer-Encoding: quoted-printable

        Gostaria de saber informa=C3=A7=C3=B5es sobre meu pedido 10001.

        *Pedro Augusto de Oliveira*
        """;
    String body = EmlTextExtractor.extractBody(raw);
    assertThat(body).contains("pedido 10001");
    assertThat(body).doesNotContain("Received:");
    assertThat(body).contains("informações");
  }

  @Test
  void buildContentExtract_metadata() {
    String raw =
        """
        From: Pedro Augusto <pedro@example.com>
        Subject: Teste Order 1
        Content-Type: text/plain; charset=UTF-8

        Pergunto do pedido 10001.
        """;
    String extract = EmlTextExtractor.buildContentExtract(raw);
    assertThat(extract).contains("from_email: pedro@example.com");
    assertThat(extract).contains("customer_name: Pedro Augusto");
    assertThat(extract).doesNotContain("order_ids:");
    assertThat(extract).contains("subject: Teste Order 1");
  }
}