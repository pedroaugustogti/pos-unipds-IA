package com.acme.lab.inbox.intake;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.acme.lab.inbox.domain.triage.TriageFocus;
import com.acme.lab.inbox.domain.triage.TriageHistoryPoint;
import com.acme.lab.inbox.domain.triage.TriageIds;
import com.acme.lab.inbox.domain.triage.TriageInbound;
import com.acme.lab.inbox.persistence.entity.EmailReplyEntity;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import com.acme.lab.inbox.support.EmlTextExtractor;
import com.acme.lab.inbox.support.InboundEmailFlags;
import com.acme.lab.inbox.support.InboundEmailHeaders;
import com.acme.lab.inbox.support.InboundOrderIdExtractor;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Paridade {@code triage-brief.mjs} (foco = última reply). */
public final class TriageBriefBuilder {

  private TriageBriefBuilder() {}

  public static TriageBrief build(InboxEmailEntity email, List<EmailReplyEntity> replies) {
    String raw = email.getContent();
    String subject =
        firstNonBlank(email.getSubject(), InboundEmailHeaders.extractSubject(raw));
    String body = raw != null && raw.contains("Subject:") ? EmlTextExtractor.extractBody(raw) : raw;
    String initialText = composeInitialText(subject, body, email.getContentExtract(), raw);

    List<EmailReplyEntity> sorted = replies != null ? List.copyOf(replies) : List.of();
    EmailReplyEntity lastReply = sorted.isEmpty() ? null : sorted.get(sorted.size() - 1);

    TriageFocus focus;
    String focusText;
    if (lastReply != null) {
      String replyText = readableContent(lastReply.getContent());
      focusText = replyText;
      focus =
          new TriageFocus(
              "reply",
              lastReply.getId().toString(),
              preview(replyText, 400),
              toIso(lastReply.getCreatedAt()));
    } else {
      focusText = initialText;
      focus =
          new TriageFocus(
              "initial",
              email.getId().toString(),
              preview(initialText, 400),
              toIso(email.getCreatedAt()));
    }

    String fromEmail =
        firstNonBlank(email.getEmailFrom(), InboundEmailHeaders.extractFromAddress(raw));
    String messageId = InboundEmailHeaders.extractMessageId(raw);
    String orderId = extractOrderId(focusText);
    if (orderId == null) {
      orderId = extractOrderId(initialText);
    }
    if (orderId == null) {
      orderId = extractOrderId(subject);
    }
    if (orderId == null && email.getContentExtract() != null) {
      orderId = extractOrderId(email.getContentExtract());
    }
    boolean live = InboundEmailFlags.isLiveInbound(raw);
    if (!live && fromEmail != null && !fromEmail.isBlank() && !InboundEmailFlags.isSyntheticInbound(raw)) {
      live = true;
    }
    boolean synthetic = InboundEmailFlags.isSyntheticInbound(raw);

    List<TriageHistoryPoint> historyPoints = new ArrayList<>();
    historyPoints.add(
        historyPoint(email.getId().toString(), "initial", email.getCreatedAt(), snippet(initialText)));
    for (EmailReplyEntity r : sorted) {
      String rt = readableContent(r.getContent());
      historyPoints.add(historyPoint(r.getId().toString(), "reply", r.getCreatedAt(), snippet(rt)));
    }

    TriageIds ids =
        new TriageIds(
            sorted.stream().map(r -> r.getId().toString()).toList(),
            orderId,
            null,
            fromEmail,
            messageId,
            subject);

    TriageInbound inbound =
        new TriageInbound(live, synthetic, messageId, fromEmail, subject);

    return new TriageBrief(
        email.getId().toString(),
        focus,
        ids,
        inbound,
        historyPoints,
        classifyIntent(focusText),
        sorted.size(),
        email.getStatus() != null ? email.getStatus().name() : EmailAttendanceStatus.IN_PROCESS.name(),
        toIso(email.getQueuedAt()),
        toIso(email.getConsumedAt()));
  }

  private static String classifyIntent(String text) {
    String s = text != null ? text.toLowerCase() : "";
    if (s.contains("reembolso") || s.contains("refund") || s.contains("estorno")) {
      return "refund";
    }
    if (s.contains("entrega") || s.contains("delivery") || s.contains("atrasad")) {
      return "delivery_delay";
    }
    if (s.contains("pagamento") || s.contains("payment") || s.contains("cobran")) {
      return "payment_status";
    }
    if (s.contains("produto") || s.contains("defeito") || s.contains("danificad")) {
      return "product_issue";
    }
    if (s.contains("pedido") || s.contains("order")) {
      return "order_inquiry";
    }
    return "other";
  }

  private static String extractOrderId(String text) {
    return InboundOrderIdExtractor.extract(text);
  }

  private static String composeInitialText(
      String subject, String body, String contentExtract, String rawFallback) {
    StringBuilder sb = new StringBuilder();
    if (subject != null && !subject.isBlank()) {
      sb.append(subject.trim());
    }
    if (body != null && !body.isBlank()) {
      if (!sb.isEmpty()) {
        sb.append("\n\n");
      }
      sb.append(body.trim());
    }
    if (!sb.isEmpty()) {
      return sb.toString();
    }
    if (contentExtract != null && !contentExtract.isBlank()) {
      return contentExtract;
    }
    return EmlTextExtractor.extractReadable(rawFallback);
  }

  private static String firstNonBlank(String a, String b) {
    if (a != null && !a.isBlank()) {
      return a.trim();
    }
    if (b != null && !b.isBlank()) {
      return b.trim();
    }
    return null;
  }

  private static String preview(String text, int max) {
    if (text == null) {
      return "";
    }
    return text.length() <= max ? text : text.substring(0, max);
  }

  private static String snippet(String text) {
    return preview(text != null ? text.replaceAll("\\s+", " ").trim() : "", 120);
  }

  private static String toIso(Instant instant) {
    return instant != null ? instant.toString() : null;
  }

  private static String readableContent(String raw) {
    if (raw == null || raw.isBlank()) {
      return "";
    }
    String extracted = EmlTextExtractor.extractReadable(raw);
    int bodyStart = extracted.indexOf("\n\n");
    String body = bodyStart >= 0 ? extracted.substring(bodyStart + 2).strip() : extracted;
    if (body.isBlank() && !raw.contains("Subject:")) {
      return raw.strip();
    }
    return extracted;
  }

  private static TriageHistoryPoint historyPoint(
      String id, String kind, Instant at, String snippet) {
    return new TriageHistoryPoint(id, kind, toIso(at), snippet);
  }
}