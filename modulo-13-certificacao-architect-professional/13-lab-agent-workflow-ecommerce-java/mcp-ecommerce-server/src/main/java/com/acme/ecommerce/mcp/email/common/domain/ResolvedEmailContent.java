package com.acme.ecommerce.mcp.email.common.domain;

/** Assunto e corpos após template (ou texto livre). */
public record ResolvedEmailContent(String template, String subject, String body, String html) {

  public static ResolvedEmailContent plain(String template, String subject, String body) {
    return new ResolvedEmailContent(template, subject, body, null);
  }

  public static ResolvedEmailContent withHtml(
      String template, String subject, String text, String html) {
    return new ResolvedEmailContent(template, subject, text, html);
  }
}