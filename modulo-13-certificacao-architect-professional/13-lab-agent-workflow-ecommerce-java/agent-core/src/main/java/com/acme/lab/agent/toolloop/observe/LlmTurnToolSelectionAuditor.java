package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.enums.ToolLoopAuditPhase;
import com.acme.lab.agent.toolloop.model.NarratedToolPlanFinding;
import com.acme.lab.agent.toolloop.model.ToolCallSelection;
import com.acme.lab.agent.toolloop.support.ToolLoopObsLog;
import com.acme.lab.observability.CaseAuditLogger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;


@Component
public class LlmTurnToolSelectionAuditor {

  private final CaseAuditLogger caseAuditLogger;

  public LlmTurnToolSelectionAuditor(CaseAuditLogger caseAuditLogger) {
    this.caseAuditLogger = caseAuditLogger;
  }

  void audit(
      String channel,
      int llmTurn,
      List<ToolCallSelection> selected,
      String assistantPreview,
      NarratedToolPlanFinding narration) {
    boolean hasTools = !selected.isEmpty();
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("phase", ToolLoopAuditPhase.LLM_TOOL_SELECTION.wireValue());
    attrs.put("channel", channel);
    attrs.put("llmTurn", llmTurn);
    attrs.put("hasToolCalls", hasTools);
    if (!selected.isEmpty()) {
      attrs.put(
          "toolSelections",
          selected.stream()
              .map(s -> Map.of("id", s.id(), "name", s.name(), "arguments", s.arguments()))
              .toList());
    }
    if (assistantPreview != null && !assistantPreview.isBlank()) {
      attrs.put(
          "assistantPreview",
          ToolLoopObsLog.truncate(assistantPreview, ToolLoopObsLog.MAX_TEXT_CHARS));
    }
    if (!hasTools && narration != null && narration.isSuspicious()) {
      attrs.put("narratedToolPlan", true);
      attrs.put("narrationPatterns", narration.patterns());
      attrs.put("mcpToolMentioned", narration.mcpToolMentioned());
    }
    caseAuditLogger.caseEnd(attrs);
  }
}