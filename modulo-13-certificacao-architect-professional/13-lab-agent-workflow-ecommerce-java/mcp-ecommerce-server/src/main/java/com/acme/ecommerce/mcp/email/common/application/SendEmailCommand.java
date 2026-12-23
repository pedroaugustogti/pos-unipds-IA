package com.acme.ecommerce.mcp.email.common.application;

/** Entrada do caso de uso send_email (MCP / API interna). */
public record SendEmailCommand(
    String to,
    String template,
    String templateVarsJson,
    String subject,
    String body,
    String emailId,
    String inReplyTo,
    String idempotencyKey) {}