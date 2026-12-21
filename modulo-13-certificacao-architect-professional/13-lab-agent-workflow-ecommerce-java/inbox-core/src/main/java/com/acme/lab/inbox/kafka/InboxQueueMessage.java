package com.acme.lab.inbox.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

/** Payload Kafka {@code emails.queue}. */
public record InboxQueueMessage(
    @JsonProperty("emailId") UUID emailId, @JsonProperty("attempt") Integer attempt) {

  public int attemptOrDefault() {
    return attempt != null && attempt > 0 ? attempt : 1;
  }
}