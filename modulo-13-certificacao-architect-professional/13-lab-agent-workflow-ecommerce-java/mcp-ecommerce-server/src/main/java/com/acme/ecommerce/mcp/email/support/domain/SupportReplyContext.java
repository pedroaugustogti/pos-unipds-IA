package com.acme.ecommerce.mcp.email.support.domain;

/** Destinatário, assunto e threading após validar o inbound de suporte. */
public record SupportReplyContext(String to, String subject, String inReplyTo) {}