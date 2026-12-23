package com.acme.ecommerce.mcp.email.support.shared.html;

final class HtmlEscaper {

  private static final String AMP = "&amp;";
  private static final String LT = "&lt;";
  private static final String GT = "&gt;";
  private static final String QUOT = "&quot;";

  private HtmlEscaper() {}

  static String escape(String value) {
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
