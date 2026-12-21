package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.enums.EcommerceMcpToolName;
import com.acme.lab.agent.toolloop.enums.NarratedToolPlanPattern;
import com.acme.lab.agent.toolloop.model.NarratedToolPlanFinding;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Component;


/**
 * Detecta quando o modelo descreveu tools em prosa/markdown sem {@code tool_use} na API — cenário
 * que não executa MCP (ver logs {@code tool_calls_narrated_only}).
 */
@Component
public class NarratedToolPlanDetector {

  public NarratedToolPlanFinding analyze(String assistantText) {
    if (assistantText == null || assistantText.isBlank()) {
      return new NarratedToolPlanFinding(Set.of(), false);
    }
    return scan(assistantText.strip());
  }

  private static NarratedToolPlanFinding scan(String assistantText) {
    EnumSet<NarratedToolPlanPattern> hit = EnumSet.noneOf(NarratedToolPlanPattern.class);
    for (NarratedToolPlanPattern p : NarratedToolPlanPattern.values()) {
      if (p.matches(assistantText)) {
        hit.add(p);
      }
    }
    boolean toolMention = EcommerceMcpToolName.anyWireNameMentionedIn(assistantText);
    return new NarratedToolPlanFinding(Set.copyOf(hit), toolMention);
  }
}