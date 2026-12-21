package com.acme.lab.agent.toolloop.tool;

import com.acme.lab.agent.toolloop.enums.ToolLoopAuditPhase;
import com.acme.lab.agent.toolloop.model.ToolCallSelection;
import com.acme.lab.observability.CaseAuditLogger;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopToolCallLogger {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopToolCallLogger.class);

  private final CaseAuditLogger caseAuditLogger;

  public ToolLoopToolCallLogger(CaseAuditLogger caseAuditLogger) {
    this.caseAuditLogger = caseAuditLogger;
  }

  public void logRound(ChatResponse response, int toolRound, String channel) {
    List<ToolCallSelection> selected = ToolCallSelection.fromResponse(response);
    if (selected.isEmpty()) {
      return;
    }
    String line = selected.stream().map(ToolCallSelection::logLine).collect(Collectors.joining("; "));
    log.info(
        "{}_tool_round_start toolRound={} count={} executing=[{}]",
        channel,
        toolRound,
        selected.size(),
        line);
    caseAuditLogger.caseEnd(
        Map.of(
            "phase",
            ToolLoopAuditPhase.TOOL_USE.wireValue(),
            "channel",
            channel,
            "toolRound",
            toolRound,
            "toolCallIds",
            selected.stream().map(ToolCallSelection::id).toList(),
            "toolNames",
            selected.stream().map(ToolCallSelection::name).toList()));
  }
}