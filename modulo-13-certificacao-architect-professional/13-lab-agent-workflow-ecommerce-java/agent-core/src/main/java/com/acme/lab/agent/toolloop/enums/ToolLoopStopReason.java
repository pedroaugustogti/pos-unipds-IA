package com.acme.lab.agent.toolloop.enums;

import java.util.List;

public enum ToolLoopStopReason {
  END_TURN("end_turn");

  private final String wireValue;

  ToolLoopStopReason(String wireValue) {
    this.wireValue = wireValue;
  }

  public String wireValue() {
    return wireValue;
  }

  public static String resolve(List<String> problems) {
    if (problems == null || problems.isEmpty()) {
      return END_TURN.wireValue;
    }
    return problems.get(0);
  }
}