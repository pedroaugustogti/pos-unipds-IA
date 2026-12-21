package com.acme.lab.agent.toolloop.tool;

import com.acme.lab.agent.toolloop.enums.ToolLoopAuditPhase;
import com.acme.lab.agent.toolloop.support.ToolLoopObsLog;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.hooks.outcome.ToolResultOutcome;
import com.acme.lab.observability.CaseAuditLogger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopToolExecutionLogger {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopToolExecutionLogger.class);

  private final CaseAuditLogger caseAuditLogger;

  public ToolLoopToolExecutionLogger(CaseAuditLogger caseAuditLogger) {
    this.caseAuditLogger = caseAuditLogger;
  }

  public void logToolRoundResults(
      ToolLoopRunState state, int toolRound, List<Message> conversationHistory) {
    List<ToolResponseMessage.ToolResponse> responses = latestToolResponses(conversationHistory);
    if (responses.isEmpty()) {
      log.warn("{}_tool_exec toolRound={} results=0", state.channel(), toolRound);
      state.flow().add("toolRound#" + toolRound + " (no results)");
      return;
    }
    for (ToolResponseMessage.ToolResponse tr : responses) {
      Boolean ok = ToolResultOutcome.inferOk(tr.responseData());
      String okLabel = ok == null ? "unknown" : ok ? "ok" : "fail";
      state.flow().add("toolRound#" + toolRound + " " + tr.name() + "=" + okLabel);
      log.info(
          "{}_tool_exec toolRound={} name={} callId={} status={} resultPreview={}",
          state.channel(),
          toolRound,
          tr.name(),
          tr.id(),
          okLabel,
          ToolLoopObsLog.truncate(tr.responseData(), ToolLoopObsLog.MAX_RESULT_CHARS));
    }
    auditBatch(state.channel(), toolRound, responses);
  }

  private void auditBatch(
      String channel, int toolRound, List<ToolResponseMessage.ToolResponse> responses) {
    List<Map<String, Object>> rows = new ArrayList<>();
    for (ToolResponseMessage.ToolResponse tr : responses) {
      Boolean ok = ToolResultOutcome.inferOk(tr.responseData());
      rows.add(
          Map.of(
              "id",
              tr.id() != null ? tr.id() : "",
              "name",
              tr.name(),
              "ok",
              ok != null ? ok : "unknown",
              "resultPreview",
              ToolLoopObsLog.truncate(tr.responseData(), ToolLoopObsLog.MAX_RESULT_CHARS)));
    }
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("phase", ToolLoopAuditPhase.TOOL_EXECUTION.wireValue());
    attrs.put("channel", channel);
    attrs.put("toolRound", toolRound);
    attrs.put("executions", rows);
    caseAuditLogger.caseEnd(attrs);
  }

  public static List<ToolResponseMessage.ToolResponse> latestToolResponses(List<Message> history) {
    if (history == null || history.isEmpty()) {
      return List.of();
    }
    for (int i = history.size() - 1; i >= 0; i--) {
      Message m = history.get(i);
      if (m instanceof ToolResponseMessage trm && !trm.getResponses().isEmpty()) {
        return trm.getResponses();
      }
    }
    return List.of();
  }
}