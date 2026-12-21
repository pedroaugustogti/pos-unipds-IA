package com.acme.lab.agent.toolloop.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.ToolResponseMessage;

class ToolLoopToolExecutionLoggerTest {

  @Test
  void latestToolResponsesFromTail() {
    var trm =
        ToolResponseMessage.builder()
            .responses(
                List.of(
                    new ToolResponseMessage.ToolResponse("1", "lookup_order", "{\"ok\":true}")))
            .build();
    assertEquals(1, ToolLoopToolExecutionLogger.latestToolResponses(List.of(trm)).size());
  }
}