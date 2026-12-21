package com.acme.ecommerce.mcp.email.support;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Chaves JSON, headers MIME e regras de template — única fonte para o fluxo send_email. */
public final class EmailSendConstants {

  public static final String JSON_OK = "ok";
  public static final String JSON_ERROR = "error";
  public static final String JSON_REPLAYED = "replayed";
  public static final String JSON_IDEMPOTENCY_KEY = "idempotency_key";

  public static final String FIELD_STATUS = "status";
  public static final String FIELD_PROVIDER = "provider";
  public static final String FIELD_FROM = "from";
  public static final String FIELD_TO = "to";
  public static final String FIELD_SUBJECT = "subject";
  public static final String FIELD_TEMPLATE = "template";
  public static final String FIELD_EMAIL_ID = "email_id";
  public static final String FIELD_IN_REPLY_TO = "in_reply_to";
  public static final String FIELD_MESSAGE_ID = "message_id";
  public static final String FIELD_OUTBOX_PATH = "outbox_path";
  public static final String FIELD_REPLY_ID = "reply_id";

  public static final String STATUS_QUEUED_LOCAL = "queued_local";
  public static final String STATUS_SENT = "sent";

  public static final String FIELD_FALLBACK = "fallback";
  public static final String FIELD_FALLBACK_REASON = "fallback_reason";
  public static final String FIELD_DELIVERED = "delivered";

  public static final String HEADER_IN_REPLY_TO = "In-Reply-To";
  public static final String HEADER_REFERENCES = "References";
  public static final String HEADER_X_LAB_EMAIL_ID = "X-Lab-Email-Id";
  public static final String HEADER_X_LAB_EMAIL_TEMPLATE = "X-Lab-Email-Template";

  public static final String DEFAULT_STORE_NAME = "Acme Commerce";
  public static final String DEFAULT_REPLY_SUBJECT = "Re: seu contato";
  public static final String RE_SUBJECT_PREFIX = "Re: ";
  public static final String RE_SUBJECT_PATTERN = "(?i)^re\\s*:";

  public static final String SYNTHETIC_MESSAGE_ID_DOMAIN = "@lab.inbound>";
  public static final String SYNTHETIC_MESSAGE_ID_PREFIX = "<";

  public static final String IDEMPOTENCY_KEY_PREFIX = "send-";
  public static final int IDEMPOTENCY_HASH_HEX_CHARS = 24;
  public static final String HASH_ALGORITHM_SHA_256 = "SHA-256";

  public static final String DEFAULT_OUTBOX_DIR_NAME = "lab-email-outbox";
  public static final String CONFIG_EMAIL_FROM_REQUIRED = "acme.mcp.email-from obrigatório";

  public static final Set<String> SUPPORT_REPLY_TEMPLATES =
      Set.of("support-refund", "support-delivery", "support-payment");

  public static final Map<String, List<String>> TEMPLATE_REQUIRED_VARS =
      Map.of(
          "support-refund",
          List.of(
              "refund_status",
              "refund_amount",
              "refund_reason",
              "case_id",
              "order_number"),
          "support-delivery",
          List.of("case_id", "order_number"),
          "support-payment",
          List.of("payment_status", "payment_amount", "case_id", "order_number"));

  public static final String SQL_SELECT_INBOUND =
      """
      SELECT id::text, content, subject, email_from, inbound_message_id
      FROM emails WHERE id = ?::uuid LIMIT 1
      """;

  public static final String SQL_INSERT_REPLY =
      "INSERT INTO email_replies (email_id, content) VALUES (?::uuid, ?) RETURNING id";

  private EmailSendConstants() {}
}