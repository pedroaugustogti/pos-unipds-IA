package com.acme.lab.agent.toolloop.enums;

/** Canal de observabilidade / logs do loop (`lead`, `router`, subagent, …). */
public enum ToolLoopChannel {
  LEAD("lead"),
  ROUTER("router"),
  DEFAULT("tool_loop");

  private final String logName;

  ToolLoopChannel(String logName) {
    this.logName = logName;
  }

  public String logName() {
    return logName;
  }

  public static String resolve(String channel) {
    if (channel == null || channel.isBlank()) {
      return DEFAULT.logName;
    }
    return channel.trim();
  }
}