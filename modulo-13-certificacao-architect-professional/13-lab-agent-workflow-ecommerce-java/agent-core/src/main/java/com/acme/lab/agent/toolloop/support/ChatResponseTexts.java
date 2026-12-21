package com.acme.lab.agent.toolloop.support;

import org.springframework.ai.chat.model.ChatResponse;

public final class ChatResponseTexts {

  private ChatResponseTexts() {}

  public static String assistantText(ChatResponse response) {
    if (response == null
        || response.getResult() == null
        || response.getResult().getOutput() == null) {
      return "";
    }
    String text = response.getResult().getOutput().getText();
    return text != null ? text : "";
  }
}