package com.acme.ecommerce.mcp.email.support.enrich;

final class HtmlEscaper {

  private HtmlEscaper() {}

  static String escape(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }
}