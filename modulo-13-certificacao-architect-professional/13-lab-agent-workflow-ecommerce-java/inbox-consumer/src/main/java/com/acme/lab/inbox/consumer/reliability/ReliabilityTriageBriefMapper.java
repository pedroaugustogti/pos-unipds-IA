package com.acme.lab.inbox.consumer.reliability;

import com.acme.lab.eval.reliability.ReliabilityTriageBrief;
import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.domain.triage.TriageDocument;

/** Adapter inbox → {@link ReliabilityTriageBrief}. */
public final class ReliabilityTriageBriefMapper {

  private ReliabilityTriageBriefMapper() {}

  public static ReliabilityTriageBrief from(
      String emailId, String intent, String contentExtract) {
    return new ReliabilityTriageBrief(
        emailId, nullToEmpty(intent), null, null, preview(contentExtract, 400), false);
  }

  public static ReliabilityTriageBrief from(TriageBrief brief, String intentOverride) {
    String intent =
        intentOverride != null && !intentOverride.isBlank() ? intentOverride : brief.intent();
    return new ReliabilityTriageBrief(
        brief.emailId(),
        nullToEmpty(intent),
        brief.ids() != null ? brief.ids().orderId() : null,
        brief.ids() != null ? brief.ids().fromEmail() : null,
        brief.focus() != null ? brief.focus().preview() : null,
        brief.inbound() != null && brief.inbound().live());
  }

  public static ReliabilityTriageBrief from(TriageDocument document) {
    return new ReliabilityTriageBrief(
        document.emailId(),
        nullToEmpty(document.intent()),
        document.ids() != null ? document.ids().orderId() : null,
        document.ids() != null ? document.ids().fromEmail() : null,
        document.focus() != null ? document.focus().preview() : null,
        document.inbound() != null && document.inbound().live());
  }

  private static String nullToEmpty(String value) {
    return value == null ? "" : value;
  }

  private static String preview(String text, int max) {
    if (text == null) {
      return "";
    }
    return text.length() <= max ? text : text.substring(0, max);
  }
}