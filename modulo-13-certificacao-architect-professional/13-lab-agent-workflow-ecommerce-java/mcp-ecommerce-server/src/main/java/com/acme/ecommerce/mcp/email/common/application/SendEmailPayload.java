package com.acme.ecommerce.mcp.email.common.application;

import com.acme.ecommerce.mcp.email.common.EmailSendConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SendEmailPayload(
    String status,
    String provider,
    String from,
    String to,
    String subject,
    String template,
    String email_id,
    String in_reply_to,
    String message_id,
    String outbox_path,
    String reply_id,
    String idempotency_key,
    boolean replayed,
    Boolean fallback,
    String fallback_reason,
    List<String> delivered) {

  public SendEmailPayload withReplay(String idempotencyKey) {
    return new SendEmailPayload(
        status,
        provider,
        from,
        to,
        subject,
        template,
        email_id,
        in_reply_to,
        message_id,
        outbox_path,
        reply_id,
        idempotencyKey,
        true,
        fallback,
        fallback_reason,
        delivered);
  }

  public Map<String, Object> toMcpMap() {
    LinkedHashMap<String, Object> map = new LinkedHashMap<>();
    map.put(EmailSendConstants.JSON_OK, true);
    map.put(EmailSendConstants.FIELD_STATUS, status);
    map.put(EmailSendConstants.FIELD_PROVIDER, provider);
    map.put(EmailSendConstants.FIELD_FROM, from);
    map.put(EmailSendConstants.FIELD_TO, to);
    map.put(EmailSendConstants.FIELD_SUBJECT, subject);
    map.put(EmailSendConstants.FIELD_TEMPLATE, template);
    map.put(EmailSendConstants.FIELD_EMAIL_ID, email_id);
    map.put(EmailSendConstants.FIELD_IN_REPLY_TO, in_reply_to);
    map.put(EmailSendConstants.FIELD_MESSAGE_ID, message_id);
    if (outbox_path != null) {
      map.put(EmailSendConstants.FIELD_OUTBOX_PATH, outbox_path);
    }
    map.put(EmailSendConstants.FIELD_REPLY_ID, reply_id);
    map.put(EmailSendConstants.JSON_IDEMPOTENCY_KEY, idempotency_key);
    map.put(EmailSendConstants.JSON_REPLAYED, replayed);
    if (Boolean.TRUE.equals(fallback)) {
      map.put(EmailSendConstants.FIELD_FALLBACK, true);
      map.put(EmailSendConstants.FIELD_FALLBACK_REASON, fallback_reason);
    }
    if (delivered != null && !delivered.isEmpty()) {
      map.put(EmailSendConstants.FIELD_DELIVERED, delivered);
    }
    return map;
  }
}