package com.acme.ecommerce.mcp.email.common.template;

import java.util.List;

/** Contrato de um template: id MCP, assunto, HTML e vars obrigatórias. */
public record EmailTemplateSpec(
    String id,
    String subject,
    String htmlRelativePath,
    List<String> requiredVars,
    boolean supportReply) {

  public EmailTemplateSpec {
    requiredVars = List.copyOf(requiredVars);
  }
}
