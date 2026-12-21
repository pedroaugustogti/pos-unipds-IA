package com.acme.lab.agent.toolloop.enums;

import java.util.List;

public enum ToolLoopProblemKind {
  MAX_TOOL_TURNS("max_tool_turns"),
  HISTORY_TURN("history_turn_"),
  ROUTER_NARRATED_TOOLS("router_narrated_tools_no_native_calls"),
  ROUTER_MISSING_SEND_EMAIL("router_missing_send_email_after_lookup"),
  ROUTER_SEND_EMAIL_FAILED("router_send_email_failed");

  private final String prefix;

  ToolLoopProblemKind(String prefix) {
    this.prefix = prefix;
  }

  public boolean matches(String problem) {
    return problem != null && problem.startsWith(prefix);
  }

  public boolean anyIn(List<String> problems) {
    return problems != null && problems.stream().anyMatch(this::matches);
  }

  public String maxTurnsExceeded(int maxTurns) {
    return prefix + " exceeded: " + maxTurns;
  }

  public String message() {
    return prefix;
  }
}