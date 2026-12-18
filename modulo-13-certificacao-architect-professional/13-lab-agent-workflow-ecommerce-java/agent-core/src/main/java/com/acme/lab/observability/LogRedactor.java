package com.acme.lab.observability;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Paridade mínima {@code lib/observability/logger.mjs}. */
public final class LogRedactor {

  private static final int MAX_STRING = 300;
  private static final Set<String> EMAIL_KEYS =
      Set.of("email", "claimant_email", "customer_email", "from_email", "fromEmail", "from", "to");
  private static final Pattern SECRET_KEYS =
      Pattern.compile("(api[_-]?key|token|secret|password|authorization|cookie)", Pattern.CASE_INSENSITIVE);
  private static final Pattern CPF = Pattern.compile("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b");
  private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");

  private LogRedactor() {}

  public static String hashEmail(String email) {
    String norm = email == null ? "" : email.trim().toLowerCase();
    return "eh_" + sha256("acme-lab-obs:" + norm).substring(0, 12);
  }

  public static String redactString(String value) {
    if (value == null) {
      return "";
    }
    String s = value;
    s = EMAIL.matcher(s).replaceAll(m -> hashEmail(m.group()));
    s = CPF.matcher(s).replaceAll("***.***.***-**");
    if (s.length() > MAX_STRING) {
      s = s.substring(0, MAX_STRING) + "…[+" + (s.length() - MAX_STRING) + "]";
    }
    return s;
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> redactMap(Map<String, Object> attrs) {
    if (attrs == null || attrs.isEmpty()) {
      return Map.of();
    }
    java.util.LinkedHashMap<String, Object> out = new java.util.LinkedHashMap<>();
    for (Map.Entry<String, Object> e : attrs.entrySet()) {
      String k = e.getKey();
      Object v = e.getValue();
      if (SECRET_KEYS.matcher(k).find()) {
        out.put(k, "[REDACTED]");
      } else if (EMAIL_KEYS.contains(k) && v instanceof String s && s.contains("@")) {
        out.put(k, hashEmail(s));
      } else if (v instanceof String s) {
        out.put(k, redactString(s));
      } else if (v instanceof Map<?, ?> m) {
        out.put(k, redactMap((Map<String, Object>) m));
      } else {
        out.put(k, v);
      }
    }
    return out;
  }

  private static String sha256(String input) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      return "0000";
    }
  }
}