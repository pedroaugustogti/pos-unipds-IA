package com.acme.ecommerce.mcp.email.support.shared.html;

/** Escape mínimo de texto para dentro de HTML (blocos montados em Java). */
public final class HtmlEscaper {

  private static final String AMP = "&amp;";
  private static final String LT = "&lt;";
  private static final String GT = "&gt;";
  private static final String QUOT = "&quot;";

  private HtmlEscaper() {}

  public static String escape(String value) {
    if (value == null) {
      return "";
    }
    return value
        .replace("&", AMP)
        .replace("<", LT)
        .replace(">", GT)
        .replace("\"", QUOT);
  }
}
