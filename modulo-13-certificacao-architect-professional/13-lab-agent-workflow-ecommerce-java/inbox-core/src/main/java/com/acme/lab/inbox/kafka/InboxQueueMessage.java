package com.acme.lab.inbox.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

/** Payload em {@code emails.queue} (paridade lab 11). */
public record InboxQueueMessage(
    @JsonProperty("emailId") UUID emailId, @JsonProperty("attempt") Integer attempt) {

  public int attemptOrDefault() {
    return attempt != null && attempt > 0 ? attempt : 1;
  }
}