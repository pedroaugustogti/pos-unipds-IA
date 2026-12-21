package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.inbox.domain.triage.TriageBrief;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Prompt user compacto para {@link InboxRouterTriageService}. */
public final class RouterTriagePrompts {

  private static final Pattern ORDER_LINE =
      Pattern.compile("^(?:order|pedido)\\s*#?\\s*\\d+\\s*$", Pattern.CASE_INSENSITIVE);

  private RouterTriagePrompts() {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record RouterCaseJson(
      @JsonProperty("eid") String emailId,
      @JsonProperty("from") String fromEmail,
      @JsonProperty("subj") String subject,
      @JsonProperty("oid") String orderId,
      @JsonProperty("cid") String customerId,
      @JsonProperty("intent") String intent,
      @JsonProperty("msg") String customerMessage,
      @JsonProperty("replies") Integer replyCount) {

    static RouterCaseJson from(TriageBrief brief) {
      if (brief == null) {
        return new RouterCaseJson(null, null, null, null, null, null, null, null);
      }
      String from =
          brief.ids() != null && brief.ids().fromEmail() != null
              ? brief.ids().fromEmail()
              : brief.inbound() != null ? brief.inbound().fromEmail() : null;
      String subj =
          brief.ids() != null && brief.ids().subject() != null
              ? brief.ids().subject()
              : brief.inbound() != null ? brief.inbound().subject() : null;
      String oid = brief.ids() != null ? brief.ids().orderId() : null;
      String cid = brief.ids() != null ? brief.ids().customerId() : null;
      String preview = brief.focus() != null ? brief.focus().preview() : null;
      String msg = compactCustomerMessage(preview, subj, oid);
      String subjOut = subjectForPrompt(subj, oid);
      return new RouterCaseJson(
          brief.emailId(),
          from,
          subjOut,
          oid,
          cid,
          brief.intent(),
          msg,
          brief.replyCount() > 0 ? brief.replyCount() : null);
    }
  }

  /**
   * {@code eid} = {@code email_id} em {@code send_email} (reply na thread). {@code cid} só se
   * {@code lookup_customer}.
   */
  static String compactCustomerMessage(String preview, String subject, String orderId) {
    if (preview == null || preview.isBlank()) {
      return null;
    }
    List<String> kept = new ArrayList<>();
    for (String line : preview.split("\\R")) {
      String t = line.strip();
      if (t.isEmpty()) {
        continue;
      }
      if (isRedundantLine(t, subject, orderId)) {
        continue;
      }
      kept.add(t);
    }
    if (kept.isEmpty()) {
      return null;
    }
    return String.join(" ", kept);
  }

  static boolean isRedundantLine(String line, String subject, String orderId) {
    if (subject != null && !subject.isBlank() && line.equalsIgnoreCase(subject.strip())) {
      return true;
    }
    if (orderId != null && !orderId.isBlank()) {
      String oid = orderId.strip();
      if (line.equals(oid)) {
        return true;
      }
      if (ORDER_LINE.matcher(line).matches() && line.replaceAll("\\D", "").equals(oid)) {
        return true;
      }
      String lower = line.toLowerCase(Locale.ROOT);
      if (lower.equals("order " + oid) || lower.equals("pedido " + oid)) {
        return true;
      }
    }
    return false;
  }

  /** Assunto só quando {@code oid} ausente (fallback para achar pedido). */
  static String subjectForPrompt(String subject, String orderId) {
    if (orderId != null && !orderId.isBlank()) {
      return null;
    }
    if (subject == null || subject.isBlank()) {
      return null;
    }
    return subject.strip();
  }

  public static String userMessage(TriageBrief brief, ObjectMapper objectMapper)
      throws JsonProcessingException {
    return objectMapper.writeValueAsString(RouterCaseJson.from(brief));
  }
}