package com.acme.ecommerce.mcp.email.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

public final class SendIdempotencyKeyFactory {

  private SendIdempotencyKeyFactory() {}

  public static String resolve(String explicitKey, SendEnvelope envelope) {
    if (explicitKey != null && !explicitKey.isBlank()) {
      return explicitKey;
    }
    return digestKey(envelope);
  }

  private static String digestKey(SendEnvelope envelope) {
    try {
      String raw =
          envelope.to()
              + "|"
              + envelope.subject()
              + "|"
              + envelope.body()
              + "|"
              + (envelope.emailId() != null ? envelope.emailId() : "")
              + "|"
              + (envelope.template() != null ? envelope.template() : "");
      MessageDigest md = MessageDigest.getInstance(EmailSendConstants.HASH_ALGORITHM_SHA_256);
      byte[] hash = md.digest(raw.getBytes(StandardCharsets.UTF_8));
      return EmailSendConstants.IDEMPOTENCY_KEY_PREFIX
          + HexFormat.of()
              .formatHex(hash)
              .substring(0, EmailSendConstants.IDEMPOTENCY_HASH_HEX_CHARS);
    } catch (Exception e) {
      return EmailSendConstants.IDEMPOTENCY_KEY_PREFIX + UUID.randomUUID();
    }
  }

  public record SendEnvelope(
      String to, String subject, String body, String emailId, String template) {}
}