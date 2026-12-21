package com.acme.ecommerce.mcp.email.domain;

/** Destinatário, assunto e threading após validar o inbound de suporte. */
public record SupportReplyContext(String to, String subject, String inReplyTo) {}