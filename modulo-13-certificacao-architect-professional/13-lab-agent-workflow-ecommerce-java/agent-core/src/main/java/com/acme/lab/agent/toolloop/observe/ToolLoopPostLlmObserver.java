package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.llm.ToolLoopLlmCaller;
import com.acme.lab.agent.toolloop.model.NarratedToolPlanFinding;
import com.acme.lab.agent.toolloop.model.ToolCallSelection;
import com.acme.lab.agent.toolloop.support.ChatResponseTexts;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.observability.llm.LlmTurnUsage;
import java.util.List;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;


/**
 * Pós-{@link ToolLoopLlmCaller#call}: observa se o turno trouxe {@code tool_use} nativo ou só texto.
 */
@Component
public class ToolLoopPostLlmObserver {

  private final NarratedToolPlanDetector narratedToolPlanDetector;
  private final LlmTurnToolSelectionLogger selectionLogger;
  private final LlmTurnToolSelectionAuditor selectionAuditor;

  public ToolLoopPostLlmObserver(
      NarratedToolPlanDetector narratedToolPlanDetector,
      LlmTurnToolSelectionLogger selectionLogger,
      LlmTurnToolSelectionAuditor selectionAuditor) {
    this.narratedToolPlanDetector = narratedToolPlanDetector;
    this.selectionLogger = selectionLogger;
    this.selectionAuditor = selectionAuditor;
  }

  public void afterLlmTurn(ToolLoopRunState state, LlmTurnUsage usage, ChatResponse response) {
    List<ToolCallSelection> selected = ToolCallSelection.fromResponse(response);
    String channel = state.channel();

    if (selected.isEmpty()) {
      onTextOnlyTurn(state, usage, response, channel);
      return;
    }
    onToolCallTurn(state, usage, selected, channel);
  }

  private void onTextOnlyTurn(
      ToolLoopRunState state, LlmTurnUsage usage, ChatResponse response, String channel) {
    String preview = ChatResponseTexts.assistantText(response);
    NarratedToolPlanFinding narration = narratedToolPlanDetector.analyze(preview);
    LlmTurnToolSelectionFlow.recordNoToolCalls(state, usage.turn());
    selectionLogger.logNoToolCalls(channel, usage, preview, narration);
    selectionAuditor.audit(channel, usage.turn(), List.of(), preview, narration);
  }

  private void onToolCallTurn(
      ToolLoopRunState state,
      LlmTurnUsage usage,
      List<ToolCallSelection> selected,
      String channel) {
    LlmTurnToolSelectionFlow.recordSelections(state, usage.turn(), selected);
    selectionLogger.logSelections(channel, usage, selected);
    selectionAuditor.audit(channel, usage.turn(), selected, null, null);
  }
}