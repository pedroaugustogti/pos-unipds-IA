/**
 * Envio de e-mail do MCP, agrupado por classificação e por tipo de template.
 *
 * <ul>
 *   <li>{@code common} — pipeline compartilhado
 *   <li>{@code outbound.<tipo>} — purchase, shipped, delivered, canceled, identified, refunded
 *   <li>{@code support.<tipo>} — refund, delivery, payment
 *   <li>{@code support.shared} — enrich/HTML comuns aos replies
 * </ul>
 */
package com.acme.ecommerce.mcp.email;
