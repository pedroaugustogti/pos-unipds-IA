package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.model.NarratedToolPlanFinding;
import com.acme.lab.agent.toolloop.model.ToolCallSelection;
import com.acme.lab.agent.toolloop.support.ToolLoopObsLog;
import com.acme.lab.observability.llm.LlmTurnUsage;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


@Component
public class LlmTurnToolSelectionLogger {

  private static final Logger log = LoggerFactory.getLogger(LlmTurnToolSelectionLogger.class);

  void logNoToolCalls(
      String channel,
      LlmTurnUsage usage,
      String assistantPreview,
      NarratedToolPlanFinding narration) {
    if (narration.isSuspicious()) {
      log.warn(
          "{}_tool_calls_narrated_only llmTurn={} hint=model_wrote_tool_plan_in_text_not_tool_use"
              + " patterns={} mcpToolMentioned={}",
          channel,
          usage.turn(),
          narration.patterns(),
          narration.mcpToolMentioned());
    }
    log.info(
        "{}_llm_turn llmTurn={} durationMs={} toolCalls=0 assistantPreview={}",
        channel,
        usage.turn(),
        usage.latencyMs(),
        ToolLoopObsLog.truncate(assistantPreview, ToolLoopObsLog.MAX_TEXT_CHARS));
  }

  void logSelections(String channel, LlmTurnUsage usage, List<ToolCallSelection> selected) {
    String toolsLine =
        selected.stream().map(ToolCallSelection::logLine).collect(Collectors.joining("; "));
    log.info(
        "{}_llm_turn llmTurn={} durationMs={} toolCalls={} selected=[{}]",
        channel,
        usage.turn(),
        usage.latencyMs(),
        selected.size(),
        toolsLine);
  }
}