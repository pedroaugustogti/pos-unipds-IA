package com.acme.ecommerce.mcp.email.support.shared;

/** Enriquece template_vars específicas de um template de suporte. */
public interface SupportTemplateEnrichmentStrategy {

  String templateId();

  void enrich(SupportEnrichmentContext context);
}
