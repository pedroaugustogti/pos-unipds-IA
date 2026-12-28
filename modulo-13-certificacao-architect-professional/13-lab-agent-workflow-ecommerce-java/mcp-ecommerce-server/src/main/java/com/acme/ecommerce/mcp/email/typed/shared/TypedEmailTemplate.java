package com.acme.ecommerce.mcp.email.typed.shared;

import java.util.List;
import java.util.Map;

/** Contrato de um serviço tipado de template: compõe o conteúdo do e-mail a partir das variáveis. */
public interface TypedEmailTemplate {

  EmailTemplateType templateType();

  /** Variáveis que precisam estar preenchidas antes da composição. */
  List<String> requiredVars();

  /** Monta assunto, texto e HTML a partir das variáveis de entrada. */
  TypedEmailContent compose(Map<String, ?> vars);

  default String templateId() {
    return templateType().templateId();
  }

  default boolean supportReply() {
    return templateType().supportReply();
  }
}
