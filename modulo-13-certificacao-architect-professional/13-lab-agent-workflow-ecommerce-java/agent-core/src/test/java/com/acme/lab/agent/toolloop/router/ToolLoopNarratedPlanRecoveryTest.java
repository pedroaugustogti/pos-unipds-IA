package com.acme.lab.agent.toolloop.router;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.acme.lab.agent.ToolLoopRequest;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.agent.toolloop.llm.ToolLoopLlmCaller;
import com.acme.lab.agent.toolloop.observe.NarratedToolPlanDetector;
import com.acme.lab.agent.toolloop.prompt.ToolLoopChatOptionsFactory;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;

/** Triagem (lead e router) não pode terminar em plano narrado sem tool_use. */
class ToolLoopNarratedPlanRecoveryTest {

  private final ToolLoopChatOptionsFactory factory = new ToolLoopChatOptionsFactory();
  private final ToolLoopLlmCaller llmCaller = mock(ToolLoopLlmCaller.class);
  private final ToolLoopRouterReplyCompletion completion =
      new ToolLoopRouterReplyCompletion(factory, llmCaller, new NarratedToolPlanDetector());
  private final ToolCallback tool = mock(ToolCallback.class);

  @Test
  void leadFirstTurnIsForcedToUseToolWhenToolsExist() {
    ToolLoopRequest request = ToolLoopRequest.lead("caso", new ToolCallback[] {tool}, 4, 800, false);

    ToolCallingChatOptions options =
        factory.create(List.of(tool), request, com.acme.lab.agent.toolloop.enums.ToolLoopToolUsePolicy.FORCE_ANY);

    AnthropicChatOptions anthropic = assertInstanceOf(AnthropicChatOptions.class, options);
    assertTrue(anthropic.getToolChoice() != null && anthropic.getToolChoice().isAny());
  }

  @Test
  void narratedTextAfterToolsTriggersForcedRetryForLead() {
    ToolLoopRunState state = stateAfterToolRound("lead", "Chamada 1: lookup_order\n```json\n{}\n```");
    ToolLoopRequest request = ToolLoopRequest.lead("caso", new ToolCallback[] {tool}, 4, 800, false);

    boolean retried = completion.recoverNarratedPlanAfterTools(state, request, List.of(tool));

    assertTrue(retried);
    assertTrue(state.flow().contains("recovery_narrated_nudge#1"));
  }

  @Test
  void finalPlainTextAfterToolsIsNotRetried() {
    ToolLoopRunState state =
        stateAfterToolRound("lead", "intent: refund\norder_id: 10005\nresolved: no");
    ToolLoopRequest request = ToolLoopRequest.lead("caso", new ToolCallback[] {tool}, 4, 800, false);

    assertFalse(completion.recoverNarratedPlanAfterTools(state, request, List.of(tool)));
    verify(llmCaller, never()).callAndAudit(state);
  }

  @Test
  void narratedRecoveryIsCappedAtTwoAttempts() {
    ToolLoopRunState state = stateAfterToolRound("lead", "Chamada 1: send_email\n```");
    state.flow().add("recovery_narrated_nudge#1");
    state.flow().add("recovery_narrated_nudge#2");
    ToolLoopRequest request = ToolLoopRequest.lead("caso", new ToolCallback[] {tool}, 4, 800, false);

    assertFalse(completion.recoverNarratedPlanAfterTools(state, request, List.of(tool)));
  }

  private static ToolLoopRunState stateAfterToolRound(String channel, String text) {
    ToolLoopRunState state = new ToolLoopRunState(channel, 6, new Prompt("caso"));
    state.incrementToolRound();
    state.response(new ChatResponse(List.of(new Generation(new AssistantMessage(text)))));
    return state;
  }
}
