package com.acme.lab.agent.toolloop.enums;

import java.util.List;

/** Subtipo agregado do resultado do loop (métricas / case report). */
public enum ToolLoopOutcomeSubtype {
  SUCCESS("success"),
  MAX_TURNS("max_turns"),
  HISTORY_INTEGRITY("history_integrity");

  private final String wireValue;

  ToolLoopOutcomeSubtype(String wireValue) {
    this.wireValue = wireValue;
  }

  public String wireValue() {
    return wireValue;
  }

  public static ToolLoopOutcomeSubtype fromProblems(List<String> problems) {
    if (ToolLoopProblemKind.MAX_TOOL_TURNS.anyIn(problems)) {
      return MAX_TURNS;
    }
    if (ToolLoopProblemKind.HISTORY_TURN.anyIn(problems)) {
      return HISTORY_INTEGRITY;
    }
    return SUCCESS;
  }
}