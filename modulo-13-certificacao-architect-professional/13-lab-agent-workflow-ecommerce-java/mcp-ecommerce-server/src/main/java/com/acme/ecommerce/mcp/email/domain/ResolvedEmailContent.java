package com.acme.ecommerce.mcp.email.domain;

/** Assunto e corpo após template (ou texto livre). */
public record ResolvedEmailContent(String template, String subject, String body) {

  public static ResolvedEmailContent plain(String template, String subject, String body) {
    return new ResolvedEmailContent(template, subject, body);
  }
}