package com.acme.ecommerce.mcp.email.typed.shared;

/** Conteúdo composto de um e-mail tipado. */
public record TypedEmailContent(String subject, String text, String html) {}
