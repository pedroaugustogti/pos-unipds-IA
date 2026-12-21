package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.enums.ToolLoopAuditPhase;
import com.acme.lab.agent.toolloop.model.ToolLoopResult;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.observability.CaseAuditLogger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopRunSummarizer {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopRunSummarizer.class);

  private final CaseAuditLogger caseAuditLogger;

  public ToolLoopRunSummarizer(CaseAuditLogger caseAuditLogger) {
    this.caseAuditLogger = caseAuditLogger;
  }

  public void summarize(ToolLoopRunState state, ToolLoopResult result) {
    String flowLine = state.flow().isEmpty() ? "—" : String.join(" → ", state.flow());
    String problems =
        result.problems() == null || result.problems().isEmpty()
            ? "none"
            : result.problems().stream().collect(Collectors.joining("; "));
    log.info(
        "{}_loop_done llmTurns={} toolRounds={} stopReason={} subtype={} problems={} flow={}",
        state.channel(),
        state.llmTurnCount(),
        result.toolRounds(),
        result.stopReason(),
        result.subtype(),
        problems,
        flowLine);
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("phase", ToolLoopAuditPhase.LOOP_SUMMARY.wireValue());
    attrs.put("channel", state.channel());
    attrs.put("llmTurns", state.llmTurnCount());
    attrs.put("toolRounds", result.toolRounds());
    attrs.put("stopReason", result.stopReason());
    attrs.put("subtype", result.subtype());
    attrs.put("problems", result.problems() != null ? result.problems() : List.of());
    attrs.put("flow", List.copyOf(state.flow()));
    caseAuditLogger.caseEnd(attrs);
  }
}