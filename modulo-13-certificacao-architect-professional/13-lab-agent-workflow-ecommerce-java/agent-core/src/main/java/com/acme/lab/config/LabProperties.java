package com.acme.lab.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acme.lab")
public record LabProperties(
    String leadModel,
    int maxToolTurns,
    boolean harnessDryRun,
    boolean orchestratedCase,
    /** Estado mutável (cases, audit, approvals, harness output, model-reliability). */
    String dataDir,
    String casesOutputDir,
    int compactToolResultMaxChars,
    boolean historyRollupEnabled,
    /** Teto de tokens de saída no router inbox (custo/latência). 0 = só default do provider. */
    int routerMaxOutputTokens,
    /** Ex-{@code lab/config/router.json} {@code maxTurns}. */
    int routerMaxTurns) {

  public LabProperties {
    if (routerMaxOutputTokens < 0) {
      routerMaxOutputTokens = 0;
    }
    if (routerMaxTurns < 1) {
      routerMaxTurns = 8;
    }
  }

  public Path dataDirPath() {
    if (dataDir == null || dataDir.isBlank()) {
      throw new IllegalStateException("acme.lab.data-dir é obrigatório");
    }
    return Path.of(dataDir).toAbsolutePath().normalize();
  }
}