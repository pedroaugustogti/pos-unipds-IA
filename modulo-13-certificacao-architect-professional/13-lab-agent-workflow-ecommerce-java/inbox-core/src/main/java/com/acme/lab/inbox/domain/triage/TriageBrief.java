package com.acme.lab.inbox.domain.triage;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Brief de triage antes de enrich (paridade {@code triage-brief.mjs}). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TriageBrief(
    String emailId,
    TriageFocus focus,
    TriageIds ids,
    TriageInbound inbound,
    List<TriageHistoryPoint> historyPoints,
    String intent,
    int replyCount,
    String status,
    String queuedAt,
    String consumedAt) {

  public TriageBrief compactForModel() {
    return new TriageBrief(
        emailId, focus, ids, inbound, null, intent, replyCount, null, null, null);
  }
}