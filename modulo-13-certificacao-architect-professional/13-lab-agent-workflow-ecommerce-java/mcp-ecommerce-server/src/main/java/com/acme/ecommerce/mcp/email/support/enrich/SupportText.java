package com.acme.ecommerce.mcp.email.support.enrich;

import java.util.Locale;

/** Parsing de valores MCP / template_vars. */
public final class SupportText {

  private SupportText() {}

  public static String text(Object value) {
    if (value == null) {
      return null;
    }
    String s = String.valueOf(value).trim();
    return s.isEmpty() ? null : s;
  }

  public static String normalizeToken(String raw) {
    return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
  }
}