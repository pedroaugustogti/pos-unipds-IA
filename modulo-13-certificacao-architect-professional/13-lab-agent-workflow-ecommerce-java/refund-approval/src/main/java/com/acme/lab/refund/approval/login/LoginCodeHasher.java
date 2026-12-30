package com.acme.lab.refund.approval.login;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HMAC-SHA256 do código de login, com o segredo de token como chave. O código tem só 10^6 valores, então um
 * hash simples seria revertido em segundos; com a chave, quem lê o banco não consegue testar códigos. O id da
 * linha entra na mensagem para que um mesmo código não gere o mesmo hash em duas linhas.
 */
final class LoginCodeHasher {

  private final byte[] key;

  LoginCodeHasher(String secret) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalStateException(
          "ACME_APPROVAL_TOKEN_SECRET vazio: sem ele o código de login não pode ser guardado com segurança");
    }
    this.key = secret.getBytes(StandardCharsets.UTF_8);
  }

  String hash(UUID id, String code) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      byte[] digest = mac.doFinal((id + ":" + code).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException | InvalidKeyException e) {
      throw new IllegalStateException("HmacSHA256 indisponível", e);
    }
  }

  /** Comparação em tempo constante. */
  boolean matches(String storedHash, UUID id, String code) {
    byte[] expected = hash(id, code).getBytes(StandardCharsets.UTF_8);
    return MessageDigest.isEqual(expected, storedHash.trim().getBytes(StandardCharsets.UTF_8));
  }
}
