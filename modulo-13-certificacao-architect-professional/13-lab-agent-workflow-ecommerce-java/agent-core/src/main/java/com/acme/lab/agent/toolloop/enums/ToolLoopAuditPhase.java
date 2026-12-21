package com.acme.lab.agent.toolloop.enums;

/** Valores de {@code phase} em {@code caseEnd} do loop. */
public enum ToolLoopAuditPhase {
  LLM_TURN("llm.turn"),
  TOOL_USE("tool_use"),
  LLM_TOOL_SELECTION("llm_tool_selection"),
  TOOL_EXECUTION("tool_execution"),
  LOOP_SUMMARY("tool_loop_summary"),
  CONTEXT_ROLLUP("context_rollup"),
  TOOL_RESULT_TRUNCATED("tool_result_truncated"),
  TOOL_RETURN_DIRECT("tool_return_direct");

  private final String wireValue;

  ToolLoopAuditPhase(String wireValue) {
    this.wireValue = wireValue;
  }

  public String wireValue() {
    return wireValue;
  }
}