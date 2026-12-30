package com.acme.lab.refund.approval.login;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Código de login da aprovação ({@code acme.approval.login}).
 *
 * <ul>
 *   <li>{@code recipient}: e-mail do aprovador que recebe o código ({@code ACME_APPROVAL_LOGIN_EMAIL}). Vazio =
 *       login fechado: nenhum código é enviado.
 *   <li>{@code codeTtl}: validade do código (10 min).
 *   <li>{@code maxAttempts}: erros antes do bloqueio do código.
 *   <li>{@code maxSendsPerWindow} / {@code sendWindow}: limite de pedidos de código por janela.
 * </ul>
 */
@ConfigurationProperties("acme.approval.login")
public record ApprovalLoginProperties(
    String recipient,
    @DefaultValue("10m") Duration codeTtl,
    @DefaultValue("5") int maxAttempts,
    @DefaultValue("3") int maxSendsPerWindow,
    @DefaultValue("15m") Duration sendWindow) {}
