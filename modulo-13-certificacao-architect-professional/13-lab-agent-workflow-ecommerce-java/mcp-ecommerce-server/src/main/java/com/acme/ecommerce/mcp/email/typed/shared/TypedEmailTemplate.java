package com.acme.ecommerce.mcp.email.typed.shared;

import java.util.List;
import java.util.Map;

/**
 * Contrato de um tipo de template de e-mail. Cada tipo fornece a Strategy (assunto + DTO de
 * parâmetros, populado com as vars recebidas pela tool) e o HTML já com os {{param}} substituídos.
 */
public interface TypedEmailTemplate {

  EmailTemplateType templateType();

  /** Variáveis que precisam estar preenchidas antes de montar a Strategy. */
  List<String> requiredVars();

  /** Strategy do tipo, com o DTO de parâmetros preenchido a partir de {@code vars}. */
  EmailTemplateStrategy strategy(Map<String, ?> vars);

  /** HTML do template com os placeholders dos parâmetros substituídos. */
  String renderHtml(EmailTemplateParams params);

  default String templateId() {
    return templateType().templateId();
  }

  default boolean supportReply() {
    return templateType().supportReply();
  }
}
