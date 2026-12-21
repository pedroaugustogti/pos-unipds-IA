package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.enums.ToolLoopAuditPhase;
import com.acme.lab.observability.CaseAuditLogger;
import com.acme.lab.observability.llm.LlmTurnUsage;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopTurnAuditor {

  private final CaseAuditLogger caseAuditLogger;

  public ToolLoopTurnAuditor(CaseAuditLogger caseAuditLogger) {
    this.caseAuditLogger = caseAuditLogger;
  }

  public void llmTurn(String channel, LlmTurnUsage row) {
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("phase", ToolLoopAuditPhase.LLM_TURN.wireValue());
    attrs.put("channel", channel);
    attrs.put("turn", row.turn());
    attrs.put("model", row.model());
    attrs.put("input_tokens", row.inputTokens());
    attrs.put("output_tokens", row.outputTokens());
    attrs.put("cache_read_input_tokens", row.cacheReadInputTokens());
    attrs.put("cache_creation_input_tokens", row.cacheCreationInputTokens());
    attrs.put("latency_ms", row.latencyMs());
    if (!row.toolsCalled().isEmpty()) {
      attrs.put("tools_called", row.toolsCalled());
    }
    if (row.costUsd() != null) {
      attrs.put("cost_usd", row.costUsd());
      attrs.put("cost_tier", row.costTier());
      attrs.put("priced_model", row.pricedModel());
    }
    caseAuditLogger.caseEnd(attrs);
  }

  public void toolReturnDirect(String channel, int toolRound) {
    caseAuditLogger.caseEnd(
        Map.of(
            "phase",
            ToolLoopAuditPhase.TOOL_RETURN_DIRECT.wireValue(),
            "turn",
            toolRound,
            "channel",
            channel));
  }
}