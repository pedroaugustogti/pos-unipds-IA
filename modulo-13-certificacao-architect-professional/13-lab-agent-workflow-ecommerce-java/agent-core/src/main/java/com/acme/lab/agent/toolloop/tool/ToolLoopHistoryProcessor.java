package com.acme.lab.agent.toolloop.tool;

import com.acme.lab.agent.LeadHistoryCompactor;
import com.acme.lab.agent.ToolConversationIntegrity;
import com.acme.lab.agent.toolloop.enums.ToolLoopAuditPhase;
import com.acme.lab.agent.ToolLoopRequest;
import com.acme.lab.observability.CaseAuditLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopHistoryProcessor {

  private final CaseAuditLogger caseAuditLogger;
  private final ObjectMapper objectMapper;

  public ToolLoopHistoryProcessor(CaseAuditLogger caseAuditLogger, ObjectMapper objectMapper) {
    this.caseAuditLogger = caseAuditLogger;
    this.objectMapper = objectMapper;
  }

  public List<Message> afterToolExecution(
      List<Message> rawHistory, List<String> problems, int toolRound, ToolLoopRequest request) {
    List<Message> history =
        ToolConversationIntegrity.ensureHistoryIntegrity(
            rawHistory, problems, toolRound, caseAuditLogger);
    return compact(history, toolRound, request);
  }

  private List<Message> compact(List<Message> history, int turn, ToolLoopRequest request) {
    LeadHistoryCompactor.CompactResult compact =
        LeadHistoryCompactor.compact(
            history,
            turn,
            request.compactToolResultMaxChars(),
            request.historyRollupEnabled(),
            objectMapper);
    auditCompaction(compact, turn, request.channel());
    return compact.messages();
  }

  private void auditCompaction(
      LeadHistoryCompactor.CompactResult compact, int turn, String channel) {
    if (!compact.rollupSummary().isBlank()) {
      caseAuditLogger.caseEnd(
          Map.of(
              "phase",
              ToolLoopAuditPhase.CONTEXT_ROLLUP.wireValue(),
              "channel",
              channel,
              "turn",
              turn,
              "truncatedToolResults",
              compact.truncatedToolResults(),
              "rollupChars",
              compact.rollupSummary().length()));
      return;
    }
    if (compact.truncatedToolResults() > 0) {
      caseAuditLogger.caseEnd(
          Map.of(
              "phase",
              ToolLoopAuditPhase.TOOL_RESULT_TRUNCATED.wireValue(),
              "channel",
              channel,
              "turn",
              turn,
              "count",
              compact.truncatedToolResults()));
    }
  }
}