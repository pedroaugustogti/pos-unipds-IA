package com.acme.lab.inbox.domain.triage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TriageMementoTest {

  @Test
  void stripsNestedMemento() {
    TriageDocument inner =
        new TriageDocument(
            "e1",
            "RESOLVED",
            "refund",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);
    TriageDocument withPrior =
        inner.withPriorTriage(TriageMemento.capture(inner, TriageMementoReason.CONSUME_RETRY, 1L));

    TriageMemento outer = TriageMemento.capture(withPrior, TriageMementoReason.KAFKA_REDELIVERY, 2L);

    assertNull(outer.snapshot().priorTriage());
    assertEquals("kafka_redelivery", outer.reason());
  }

  @Test
  void reasonFromAttemptsPrefersRetryCount() {
    assertEquals(
        TriageMementoReason.CONSUME_RETRY, TriageMementoReason.fromAttempts(3, 1));
    assertEquals(
        TriageMementoReason.KAFKA_REDELIVERY, TriageMementoReason.fromAttempts(2, 0));
  }
}