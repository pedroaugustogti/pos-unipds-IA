package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Payload persistido em {@code email_triage_runs.brief} (jsonb). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageDocument(
    String emailId,
    String status,
    String intent,
    TriageFocus focus,
    TriageIds ids,
    TriageInbound inbound,
    List<TriageHistoryPoint> historyPoints,
    Integer replyCount,
    String queuedAt,
    String consumedAt,
    TriageGuardrail guardrail,
    TriageRoutePayload route,
    @JsonProperty("prior_triage") TriageMemento priorTriage) {

  public static TriageDocument fromBrief(TriageBrief brief) {
    return new TriageDocument(
        brief.emailId(),
        brief.status(),
        brief.intent(),
        brief.focus(),
        brief.ids(),
        brief.inbound(),
        brief.historyPoints(),
        brief.replyCount(),
        brief.queuedAt(),
        brief.consumedAt(),
        null,
        null,
        null);
  }

  public TriageDocument withIntent(String newIntent) {
    return copy(status, newIntent, guardrail, route, priorTriage);
  }

  public TriageDocument withStatus(String newStatus) {
    return copy(newStatus, intent, guardrail, route, priorTriage);
  }

  public TriageDocument withGuardrail(TriageGuardrail newGuardrail) {
    return copy(status, intent, newGuardrail, route, priorTriage);
  }

  public TriageDocument withRoute(TriageRoutePayload newRoute) {
    return copy(status, intent, guardrail, newRoute, priorTriage);
  }

  public TriageDocument withPriorTriage(TriageMemento memento) {
    return copy(status, intent, guardrail, route, memento);
  }

  private TriageDocument copy(
      String newStatus,
      String newIntent,
      TriageGuardrail newGuardrail,
      TriageRoutePayload newRoute,
      TriageMemento newPrior) {
    return new TriageDocument(
        emailId,
        newStatus,
        newIntent,
        focus,
        ids,
        inbound,
        historyPoints,
        replyCount,
        queuedAt,
        consumedAt,
        newGuardrail,
        newRoute,
        newPrior);
  }
}