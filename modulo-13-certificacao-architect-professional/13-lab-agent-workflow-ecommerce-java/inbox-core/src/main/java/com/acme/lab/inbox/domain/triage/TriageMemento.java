package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/** Memento (GoF): snapshot imutável da triage anterior antes de reprocessar. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageMemento(
    String capturedAt,
    String reason,
    @JsonProperty("prior_run_id") Long priorRunId,
    TriageDocument snapshot) {

  public static TriageMemento capture(
      TriageDocument prior, TriageMementoReason reason, Long priorRunId) {
    TriageDocument stripped = stripNestedMemento(prior);
    return new TriageMemento(
        Instant.now().toString(),
        reason != null ? reason.wireName() : "unknown",
        priorRunId,
        stripped);
  }

  private static TriageDocument stripNestedMemento(TriageDocument document) {
    if (document.priorTriage() == null) {
      return document;
    }
    return new TriageDocument(
        document.emailId(),
        document.status(),
        document.intent(),
        document.focus(),
        document.ids(),
        document.inbound(),
        document.historyPoints(),
        document.replyCount(),
        document.queuedAt(),
        document.consumedAt(),
        document.guardrail(),
        document.route(),
        null);
  }
}