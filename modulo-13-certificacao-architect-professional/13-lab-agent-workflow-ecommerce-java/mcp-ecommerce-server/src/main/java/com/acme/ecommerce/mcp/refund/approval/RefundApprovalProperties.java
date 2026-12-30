package com.acme.ecommerce.mcp.refund.approval;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Aprovação humana de reembolso ({@code acme.refund-approval}).
 *
 * <ul>
 *   <li>{@code recipients}: lista de destinatários do pedido de aprovação (arquivo de configuração).
 *   <li>{@code publicBaseUrl}: endereço público do módulo refund-approval (domínio do túnel). Nunca localhost.
 *   <li>{@code tokenSecret}: segredo do HMAC dos tokens, de {@code ACME_APPROVAL_TOKEN_SECRET}. Vazio =
 *       aprovação fechada (nenhum e-mail é enviado e o reembolso continua bloqueado).
 * </ul>
 */
@ConfigurationProperties("acme.refund-approval")
public record RefundApprovalProperties(
    List<String> recipients,
    @DefaultValue("https://aprovacao.guardiaofamilia.com.br") String publicBaseUrl,
    @DefaultValue("Acme Commerce") String storeName,
    String tokenSecret) {}
