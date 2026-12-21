package com.acme.lab.agent.toolloop.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ToolLoopOutcomeSubtypeTest {

  @Test
  void classifiesProblems() {
    assertEquals(
        ToolLoopOutcomeSubtype.SUCCESS, ToolLoopOutcomeSubtype.fromProblems(List.of()));
    assertEquals(
        ToolLoopOutcomeSubtype.MAX_TURNS,
        ToolLoopOutcomeSubtype.fromProblems(List.of("max_tool_turns exceeded: 3")));
    assertEquals(
        ToolLoopOutcomeSubtype.HISTORY_INTEGRITY,
        ToolLoopOutcomeSubtype.fromProblems(List.of("history_turn_2 orphan tool")));
  }
}