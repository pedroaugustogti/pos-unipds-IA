package com.acme.lab.inbox.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class InboundOrderIdExtractorTest {

  @Test
  void evershopPedidoNumber() {
    assertEquals(
        "10001",
        InboundOrderIdExtractor.extract(
            "Recebi o pedido 10001 com a embalagem amassada. Quero reembolso."));
  }

  @Test
  void legacyOrdFixture() {
    assertEquals("ORD-1001", InboundOrderIdExtractor.extract("reembolso ORD-1001"));
  }

  @Test
  void orderIdLabel() {
    assertEquals("10002", InboundOrderIdExtractor.extract("order_id: 10002"));
  }

  @Test
  void blank() {
    assertNull(InboundOrderIdExtractor.extract("   "));
  }
}