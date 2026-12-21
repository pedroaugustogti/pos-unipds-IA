package com.acme.ecommerce.mcp.email.support.enrich;

/** Enriquece template_vars específicas de um {@link SupportEmailTemplate}. */
public interface SupportTemplateEnrichmentStrategy {

  SupportEmailTemplate template();

  void enrich(SupportEnrichmentContext context);
}