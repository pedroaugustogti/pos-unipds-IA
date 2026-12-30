package com.acme.lab.inbox.approval;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Token de decisão de reembolso: payload assinado com HMAC-SHA256 (segredo em variável de ambiente).
 * O token amarra solicitação, destinatário, argumentos e ação; não tem prazo de expiração. Uso único é
 * garantido no banco (só o hash SHA-256 do token é guardado). Formato: base64url(payload) "." base64url(mac).
 */
public final class ApprovalTokens {

  public enum Action {
    APPROVE,
    REJECT
  }

  /** Conteúdo verificado de um token. */
  public record Claims(UUID requestId, String recipientHash, String argsHash, Action action, String nonce) {}

  private static final String VERSION = "v1";
  private static final int MIN_SECRET_LENGTH = 32;
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();

  private ApprovalTokens() {}

  /** Emite token assinado. Exige segredo com pelo menos 32 caracteres. */
  public static String issue(String secret, Claims claims) {
    requireSecret(secret);
    String payload =
        String.join(
            "|",
            VERSION,
            claims.requestId().toString(),
            claims.recipientHash(),
            claims.argsHash(),
            claims.action().name(),
            claims.nonce());
    String payloadPart = B64.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    return payloadPart + "." + B64.encodeToString(mac(secret, payloadPart));
  }

  /** Verifica a assinatura e devolve o conteúdo. Vazio se o token for inválido ou adulterado. */
  public static Optional<Claims> verify(String secret, String token) {
    requireSecret(secret);
    if (token == null) {
      return Optional.empty();
    }
    int dot = token.indexOf('.');
    if (dot <= 0 || dot == token.length() - 1) {
      return Optional.empty();
    }
    String payloadPart = token.substring(0, dot);
    byte[] givenMac;
    try {
      givenMac = B64_DEC.decode(token.substring(dot + 1));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
    if (!MessageDigest.isEqual(givenMac, mac(secret, payloadPart))) {
      return Optional.empty();
    }
    try {
      String payload = new String(B64_DEC.decode(payloadPart), StandardCharsets.UTF_8);
      String[] parts = payload.split("\\|", -1);
      if (parts.length != 6 || !VERSION.equals(parts[0])) {
        return Optional.empty();
      }
      return Optional.of(
          new Claims(
              UUID.fromString(parts[1]), parts[2], parts[3], Action.valueOf(parts[4]), parts[5]));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  /** Nonce aleatório (16 bytes) para tornar cada token único. */
  public static String newNonce() {
    byte[] bytes = new byte[16];
    RANDOM.nextBytes(bytes);
    return B64.encodeToString(bytes);
  }

  /** Hash do destinatário (e-mail normalizado): o token não carrega o e-mail em texto. */
  public static String recipientHash(String email) {
    return sha256Hex(email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
  }

  /** Hash dos argumentos cobertos pela aprovação. Não inclui idempotency key. */
  public static String argsHash(
      String orderNumber, String claimantEmail, long amountCents, String currency, String reasonId) {
    return sha256Hex(
        String.join(
            "|",
            norm(orderNumber).toUpperCase(Locale.ROOT),
            norm(claimantEmail).toLowerCase(Locale.ROOT),
            Long.toString(amountCents),
            norm(currency).toUpperCase(Locale.ROOT),
            norm(reasonId)));
  }

  /** SHA-256 hex. Usado para guardar token e destinatário só como hash. */
  public static String sha256Hex(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponível", e);
    }
  }

  private static byte[] mac(String secret, String payloadPart) {
    try {
      Mac hmac = Mac.getInstance("HmacSHA256");
      hmac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return hmac.doFinal(payloadPart.getBytes(StandardCharsets.UTF_8));
    } catch (Exception e) {
      throw new IllegalStateException("HMAC indisponível", e);
    }
  }

  private static void requireSecret(String secret) {
    if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
      throw new IllegalStateException(
          "segredo de token ausente ou curto: defina ACME_APPROVAL_TOKEN_SECRET (mínimo 32 caracteres)");
    }
  }

  private static String norm(String s) {
    return s == null ? "" : s.trim();
  }
}
