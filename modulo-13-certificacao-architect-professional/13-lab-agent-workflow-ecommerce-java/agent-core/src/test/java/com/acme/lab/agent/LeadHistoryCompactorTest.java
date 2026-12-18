package com.acme.lab.agent;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;

class LeadHistoryCompactorTest {

  @Test
  void truncatesToolResultsAndBuildsRollup() {
    String longBody = "{\"order_id\":\"10001\",\"customer_id\":\"42\",\"x\":\"" + "a".repeat(3000) + "\"}";
    var trm =
        ToolResponseMessage.builder()
            .responses(
                List.of(new ToolResponseMessage.ToolResponse("t1", "lookup_order", longBody)))
            .build();
    List<org.springframework.ai.chat.messages.Message> history =
        List.of(new UserMessage("lead prompt"), trm);

    var compact =
        LeadHistoryCompactor.compact(history, 2, 500, true, new ObjectMapper());
    assertTrue(compact.truncatedToolResults() >= 1);
    assertTrue(compact.rollupSummary().contains("10001"));
    assertTrue(compact.messages().size() >= 3);
  }
}