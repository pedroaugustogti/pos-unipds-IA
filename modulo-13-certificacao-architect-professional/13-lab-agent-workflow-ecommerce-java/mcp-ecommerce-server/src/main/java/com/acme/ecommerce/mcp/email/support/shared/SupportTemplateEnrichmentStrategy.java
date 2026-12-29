package com.acme.ecommerce.mcp.email.support.shared;

import java.util.Set;

/** Enriquece template_vars específicas de um template de suporte. */
public interface SupportTemplateEnrichmentStrategy {

  String templateId();

  void enrich(SupportEnrichmentContext context);

  /**
   * Chaves renderizadas sem escape ({@code {{{ }}}}). Só o enrich em Java as preenche: valores
   * vindos do agente nessas chaves são descartados antes do enrich.
   */
  default Set<String> rawHtmlKeys() {
    return Set.of();
  }
}
