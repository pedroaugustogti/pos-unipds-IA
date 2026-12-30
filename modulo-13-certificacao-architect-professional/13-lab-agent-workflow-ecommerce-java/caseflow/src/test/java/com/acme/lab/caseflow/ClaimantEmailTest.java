package com.acme.lab.caseflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ClaimantEmailTest {

  @Test
  void readsAddressFromFromHeaderWithName() {
    String mime = "From: Pedro Augusto <Pedro@Example.com>\nTo: suporte@x.com\nSubject: Oi\n\ncorpo";
    assertEquals("pedro@example.com", ClaimantEmail.fromMime(mime));
  }

  @Test
  void readsPlainAddress() {
    assertEquals("a.b@c.com", ClaimantEmail.fromMime("From: a.b@c.com\nSubject: x\n\ny"));
  }

  @Test
  void ignoresToHeaderAndReturnsNullWithoutFrom() {
    assertNull(ClaimantEmail.fromMime("To: suporte@x.com\nSubject: x\n\ny"));
  }
}
