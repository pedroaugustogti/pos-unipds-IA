package com.acme.lab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acme.lab")
public record LabProperties(
    String leadModel,
    int maxToolTurns,
    boolean harnessDryRun,
    boolean orchestratedCase,
    String nodeLabRoot,
    String policyYamlPath,
    String casesOutputDir,
    int compactToolResultMaxChars,
    boolean historyRollupEnabled,
    /** Teto de tokens de saída no router inbox (custo/latência). 0 = só default do provider. */
    int routerMaxOutputTokens) {

  public LabProperties {
    if (routerMaxOutputTokens < 0) {
      routerMaxOutputTokens = 0;
    }
  }
}