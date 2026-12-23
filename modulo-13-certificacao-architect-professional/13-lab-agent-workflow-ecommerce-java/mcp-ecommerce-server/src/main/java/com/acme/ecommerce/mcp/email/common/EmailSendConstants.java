package com.acme.ecommerce.mcp.email.common;

/** Chaves JSON, headers MIME e regras comuns do fluxo send_email. */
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

  public static final String IDEMPOTENCY_KEY_PREFIX = "send-";
  public static final int IDEMPOTENCY_HASH_HEX_CHARS = 24;
  public static final String HASH_ALGORITHM_SHA_256 = "SHA-256";

  public static final String DEFAULT_OUTBOX_DIR_NAME = "lab-email-outbox";
  public static final String CONFIG_EMAIL_FROM_REQUIRED = "acme.mcp.email-from obrigatório";

  private EmailSendConstants() {}
}
