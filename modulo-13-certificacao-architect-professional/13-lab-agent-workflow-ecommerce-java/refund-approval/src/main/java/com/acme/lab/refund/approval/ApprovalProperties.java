package com.acme.lab.refund.approval;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do aprovador ({@code acme.approval}). Usuário, senha e segredo de token vêm de variáveis de
 * ambiente definidas pelo dono do PC ({@code ACME_APPROVAL_USER}, {@code ACME_APPROVAL_PASSWORD},
 * {@code ACME_APPROVAL_TOKEN_SECRET}). Não há default para senha nem para segredo.
 */
@ConfigurationProperties("acme.approval")
public record ApprovalProperties(
    String username, String password, String tokenSecret, Db inbox, Db evershop, Rejection rejection) {

  /** Conexão de banco: inbox (aprovações) e evershop (leitura do status de pagamento). */
  public record Db(String url, String username, String password) {}

  /**
   * Recusa ({@code acme.approval.rejection}). {@code defaultReason} entra como motivo quando a recusa não traz um, e
   * é o texto que o cliente recebe no e-mail de recusa.
   */
  public record Rejection(String defaultReason) {}
}
