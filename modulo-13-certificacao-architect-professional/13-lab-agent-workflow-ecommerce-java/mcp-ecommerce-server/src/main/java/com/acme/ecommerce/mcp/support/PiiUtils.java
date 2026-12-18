package com.acme.ecommerce.mcp.support;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PiiUtils {

  private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}");

  private PiiUtils() {}

  public static String maskEmail(String email) {
    if (email == null || !email.contains("@")) {
      return email;
    }
    String[] parts = email.split("@", 2);
    String local = parts[0];
    String masked =
        local.length() <= 2
            ? local.charAt(0) + "***"
            : local.charAt(0) + "***" + local.charAt(local.length() - 1);
    return masked + "@" + parts[1];
  }

  public static Map<String, Object> redactText(String text, String mode) {
    Matcher m = EMAIL.matcher(text);
    StringBuffer sb = new StringBuffer();
    int count = 0;
    while (m.find()) {
      count++;
      String replacement = "mask".equals(mode) ? maskEmail(m.group()) : "[EMAIL]";
      m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
    }
    m.appendTail(sb);
    Map<String, Object> findings = new HashMap<>();
    findings.put("email", count);
    findings.put("cpf", 0);
    findings.put("phone", 0);
    findings.put("card", 0);
    Map<String, Object> out = new HashMap<>();
    out.put("mode", mode);
    out.put("redacted_text", sb.toString());
    out.put("findings", findings);
    out.put("total", count);
    return out;
  }
}