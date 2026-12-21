package com.acme.lab.agent.toolloop.prompt;

import com.acme.lab.agent.ToolLoopRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

@Component
public class ToolLoopPromptFactory {

  public List<ToolCallback> toolList(ToolLoopRequest request) {
    ToolCallback[] tools = request.tools() != null ? request.tools() : new ToolCallback[0];
    if (tools.length == 0) {
      return List.of();
    }
    return Arrays.asList(tools);
  }

  public Prompt initialPrompt(ToolLoopRequest request, ToolCallingChatOptions chatOptions) {
    List<Message> messages = new ArrayList<>();
    if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
      messages.add(new SystemMessage(request.systemPrompt()));
    }
    messages.add(new UserMessage(request.userPrompt()));
    return new Prompt(messages, chatOptions);
  }
}