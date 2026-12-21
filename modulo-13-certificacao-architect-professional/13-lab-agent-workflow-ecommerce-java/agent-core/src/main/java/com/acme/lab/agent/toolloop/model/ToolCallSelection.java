package com.acme.lab.agent.toolloop.model;

import com.acme.lab.agent.toolloop.support.ToolLoopObsLog;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;


public record ToolCallSelection(String id, String name, String arguments) {

  public String logLine() {
    return name + "(" + ToolLoopObsLog.truncate(arguments, ToolLoopObsLog.MAX_ARG_CHARS) + ")";
  }

  public static List<ToolCallSelection> fromResponse(ChatResponse response) {
    AssistantMessage out = assistantOutput(response);
    if (out == null || !out.hasToolCalls()) {
      return List.of();
    }
    List<ToolCallSelection> outList = new ArrayList<>();
    for (AssistantMessage.ToolCall tc : out.getToolCalls()) {
      outList.add(
          new ToolCallSelection(
              tc.id(),
              tc.name(),
              tc.arguments() != null ? tc.arguments() : ""));
    }
    return List.copyOf(outList);
  }

  private static AssistantMessage assistantOutput(ChatResponse response) {
    if (response == null
        || response.getResult() == null
        || response.getResult().getOutput() == null) {
      return null;
    }
    return response.getResult().getOutput();
  }
}