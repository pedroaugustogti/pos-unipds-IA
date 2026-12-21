/**
 * Envio de e-mail do MCP (templates lab, reply inbox, outbox local).
 *
 * <ul>
 *   <li>{@code application} — caso de uso {@code send_email}
 *   <li>{@code domain} — modelos imutáveis do fluxo
 *   <li>{@code template} — render HTML/assunto
 *   <li>{@code inbound} — correlação com e-mails recebidos
 *   <li>{@code delivery} — outbox e MIME
 *   <li>{@code persistence} — JDBC (replies, idempotência)
 *   <li>{@code support} — constantes e utilitários
 * </ul>
 */
package com.acme.ecommerce.mcp.email;