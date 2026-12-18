package com.acme.lab.inbox.obs.events;

import java.util.UUID;

public record InboxPipelineEvent(
    UUID emailId,
    InboxPipelinePhase phase,
    String level,
    PipelineEventPayload payload,
    Integer durationMs) {

  public static InboxPipelineEvent info(
      UUID emailId, InboxPipelinePhase phase, PipelineEventPayload payload) {
    return new InboxPipelineEvent(emailId, phase, "info", payload, null);
  }

  public static InboxPipelineEvent error(
      UUID emailId, InboxPipelinePhase phase, PipelineEventPayload payload) {
    return new InboxPipelineEvent(emailId, phase, "error", payload, null);
  }

  public String correlationId() {
    return emailId != null ? emailId.toString() : null;
  }
}