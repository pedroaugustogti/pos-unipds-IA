package com.acme.lab.agent;

import org.springframework.ai.tool.ToolCallback;

public record ToolLoopRequest(
    String channel,
    String systemPrompt,
    String userPrompt,
    ToolCallback[] tools,
    int maxTurns,
    int compactToolResultMaxChars,
    boolean historyRollupEnabled) {

  public static ToolLoopRequest lead(
      String userPrompt,
      ToolCallback[] tools,
      int maxTurns,
      int compactMax,
      boolean rollup) {
    return new ToolLoopRequest("lead", null, userPrompt, tools, maxTurns, compactMax, rollup);
  }

  public static ToolLoopRequest router(
      String systemPrompt,
      String userPrompt,
      ToolCallback[] tools,
      int maxTurns,
      int compactMax,
      boolean rollup) {
    return new ToolLoopRequest(
        "router", systemPrompt, userPrompt, tools, maxTurns, compactMax, rollup);
  }

  public static ToolLoopRequest subagent(
      String channel,
      String systemPrompt,
      String userPrompt,
      ToolCallback[] tools,
      int maxTurns,
      int compactMax,
      boolean rollup) {
    return new ToolLoopRequest(
        channel, systemPrompt, userPrompt, tools, maxTurns, compactMax, rollup);
  }
}