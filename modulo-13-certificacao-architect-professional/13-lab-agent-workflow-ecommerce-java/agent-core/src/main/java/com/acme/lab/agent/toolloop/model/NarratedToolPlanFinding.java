package com.acme.lab.agent.toolloop.model;

import com.acme.lab.agent.toolloop.enums.NarratedToolPlanPattern;
import java.util.Set;

/** Resultado da heurística de plano narrado (só observabilidade). */
public record NarratedToolPlanFinding(Set<NarratedToolPlanPattern> patterns, boolean mcpToolMentioned) {

  public boolean isSuspicious() {
    return !patterns.isEmpty() || mcpToolMentioned;
  }
}