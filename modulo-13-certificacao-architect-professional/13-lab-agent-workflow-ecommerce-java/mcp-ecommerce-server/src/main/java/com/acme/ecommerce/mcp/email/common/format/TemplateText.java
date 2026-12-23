package com.acme.ecommerce.mcp.email.common.format;

import java.util.Locale;

/** Parsing de valores MCP / template_vars. */
public final class TemplateText {

  private TemplateText() {}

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
