package com.acme.lab.agent;

import com.acme.lab.agent.toolloop.enums.ToolLoopChannel;
import org.springframework.ai.tool.ToolCallback;

public record ToolLoopRequest(
    String channel,
    String systemPrompt,
    String userPrompt,
    ToolCallback[] tools,
    int maxTurns,
    int compactToolResultMaxChars,
    boolean historyRollupEnabled,
    ToolLoopLlmOptions llmOptions) {

  public static ToolLoopRequest lead(
      String userPrompt,
      ToolCallback[] tools,
      int maxTurns,
      int compactMax,
      boolean rollup) {
    return new ToolLoopRequest(
        ToolLoopChannel.LEAD.logName(), null, userPrompt, tools, maxTurns, compactMax, rollup, null);
  }

  public static ToolLoopRequest router(
      String systemPrompt,
      String userPrompt,
      ToolCallback[] tools,
      int maxTurns,
      int compactMax,
      boolean rollup,
      ToolLoopLlmOptions llmOptions) {
    return new ToolLoopRequest(
        ToolLoopChannel.ROUTER.logName(),
        systemPrompt,
        userPrompt,
        tools,
        maxTurns,
        compactMax,
        rollup,
        llmOptions);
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
        channel, systemPrompt, userPrompt, tools, maxTurns, compactMax, rollup, null);
  }
}