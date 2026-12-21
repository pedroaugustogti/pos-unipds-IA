package com.acme.lab.agent.toolloop.observe;

import com.acme.lab.agent.toolloop.model.ToolCallSelection;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import java.util.List;
import java.util.stream.Collectors;


/** Atualiza {@link ToolLoopRunState#flow()} após cada turno LLM. */
final class LlmTurnToolSelectionFlow {

  private LlmTurnToolSelectionFlow() {}

  static void recordNoToolCalls(ToolLoopRunState state, int llmTurn) {
    state.flow().add("llm#" + llmTurn + " no_tool_calls");
  }

  static void recordSelections(ToolLoopRunState state, int llmTurn, List<ToolCallSelection> selected) {
    String names =
        selected.stream().map(ToolCallSelection::name).collect(Collectors.joining(","));
    state.flow().add("llm#" + llmTurn + " selected=" + names);
  }
}