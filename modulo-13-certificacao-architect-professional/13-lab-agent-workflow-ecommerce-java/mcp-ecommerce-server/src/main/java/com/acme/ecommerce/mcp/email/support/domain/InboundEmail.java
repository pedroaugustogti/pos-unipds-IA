package com.acme.ecommerce.mcp.email.support.domain;

/** Linha mínima do inbox PostgreSQL para correlação de reply. */
public record InboundEmail(
    String id, String rawContent, String subject, String emailFrom, String inboundMessageId) {}