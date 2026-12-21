package com.acme.lab.agent.toolloop.result;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

@Component
public class ToolLoopFinalTextExtractor {

  public String extract(ChatResponse response, Prompt prompt) {
    String fromResponse = textFromResponse(response);
    if (!fromResponse.isBlank()) {
      return fromResponse;
    }
    return lastAssistantText(prompt);
  }

  private static String textFromResponse(ChatResponse response) {
    if (response == null
        || response.getResult() == null
        || response.getResult().getOutput() == null) {
      return "";
    }
    String text = response.getResult().getOutput().getText();
    return text != null ? text.strip() : "";
  }

  private static String lastAssistantText(Prompt prompt) {
    for (int i = prompt.getInstructions().size() - 1; i >= 0; i--) {
      Message m = prompt.getInstructions().get(i);
      if (m instanceof AssistantMessage am) {
        String text = am.getText();
        if (text != null && !text.isBlank()) {
          return text;
        }
      }
    }
    return "";
  }
}