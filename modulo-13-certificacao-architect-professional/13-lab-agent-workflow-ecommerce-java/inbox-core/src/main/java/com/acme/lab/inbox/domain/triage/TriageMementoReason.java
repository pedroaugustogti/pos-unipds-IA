package com.acme.lab.inbox.domain.triage;

public enum TriageMementoReason {
  KAFKA_REDELIVERY("kafka_redelivery"),
  CONSUME_RETRY("consume_retry");

  private final String wireName;

  TriageMementoReason(String wireName) {
    this.wireName = wireName;
  }

  public String wireName() {
    return wireName;
  }

  public static TriageMementoReason fromAttempts(int kafkaAttempt, int retryCount) {
    if (retryCount > 0) {
      return CONSUME_RETRY;
    }
    if (kafkaAttempt > 1) {
      return KAFKA_REDELIVERY;
    }
    return null;
  }
}