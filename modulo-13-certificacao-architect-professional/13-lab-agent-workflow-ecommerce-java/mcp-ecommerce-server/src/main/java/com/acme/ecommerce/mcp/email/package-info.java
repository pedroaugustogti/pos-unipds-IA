package com.acme.ecommerce.mcp.email;

/**
 * Envio de e-mail do MCP, agrupado por classificação e por tipo de template.
 *
 * <ul>
 *   <li>{@code common} — pipeline compartilhado
 *   <li>{@code typed.shared} — enum, Strategy, registry e transporte compartilhados; cada tipo fica em {@code <subgrupo>.email} (purchase, shipped, delivery, cancel, payments, refund)</li>
 *   <li>{@code support.<tipo>} — refund, delivery, payment
 *   <li>{@code support.shared} — enrich/HTML comuns aos replies
 * </ul>
 */
