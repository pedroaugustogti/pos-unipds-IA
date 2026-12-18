package com.acme.lab.agent;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;

class ToolConversationIntegrityTest {

  @Test
  void renormalizeDuplicateIdsInSameAssistantMessage() {
    String dup = "toolu_same";
    AssistantMessage assistant =
        AssistantMessage.builder()
            .content("")
            .toolCalls(
                List.of(
                    new AssistantMessage.ToolCall(dup, "tool_use", "lookup_order", "{}"),
                    new AssistantMessage.ToolCall(dup, "tool_use", "verify_payment", "{}")))
            .build();
    ToolResponseMessage toolResult =
        ToolResponseMessage.builder()
            .responses(
                List.of(
                    new ToolResponseMessage.ToolResponse(dup, "lookup_order", "{\"ok\":true}"),
                    new ToolResponseMessage.ToolResponse(dup, "verify_payment", "{\"ok\":true}")))
            .build();

    List<Message> broken = List.of(new UserMessage("hi"), assistant, toolResult);
    assertTrue(ToolConversationIntegrity.scan(broken).duplicateToolCallIds());

    List<Message> fixed = ToolConversationIntegrity.renormalizeToolCallIds(broken);
    assertTrue(ToolConversationIntegrity.scan(fixed).ok());
  }
}