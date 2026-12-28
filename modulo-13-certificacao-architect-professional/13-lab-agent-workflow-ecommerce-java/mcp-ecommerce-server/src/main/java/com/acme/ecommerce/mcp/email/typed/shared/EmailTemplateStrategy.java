package com.acme.ecommerce.mcp.email.typed.shared;

/** Strategy de um tipo de template: qual template usar, assunto e DTO de parâmetros. */
public interface EmailTemplateStrategy {

  EmailTemplateType templateType();

  String subjectTemplate();

  EmailTemplateParams getParams();
}
