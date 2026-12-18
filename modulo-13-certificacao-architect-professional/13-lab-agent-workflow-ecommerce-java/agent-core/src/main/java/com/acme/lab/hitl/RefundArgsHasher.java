package com.acme.lab.hitl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Paridade {@code refundArgsHash} em {@code refund-policy.mjs}. */
public final class RefundArgsHasher {

  private RefundArgsHasher() {}

  public static String hash(RefundRequest args) {
    String canon =
        "[\""
            + args.orderId()
            + "\","
            + args.amountCents()
            + ",\""
            + args.reasonId()
            + "\",\""
            + args.currency().toUpperCase()
            + "\"]";
    return sha256(canon);
  }

  private static String sha256(String input) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}