package com.acme.lab.agent.toolloop.router;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import com.acme.lab.agent.ToolLoopRequest;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.agent.toolloop.enums.ToolLoopToolUsePolicy;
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

/** Triagem: tool_use obrigatório até o send_email; texto narrado corta o fluxo. */
class ToolLoopNarratedPlanRecoveryTest {

  private final ToolLoopChatOptionsFactory factory = new ToolLoopChatOptionsFactory();
  private final ToolLoopRouterReplyCompletion completion =
      new ToolLoopRouterReplyCompletion(
          factory, mock(ToolLoopLlmCaller.class), new NarratedToolPlanDetector());
  private final ToolCallback tool = mock(ToolCallback.class);
  private final ToolLoopRequest lead =
      ToolLoopRequest.lead("caso", new ToolCallback[] {tool}, 4, 800, false);

  @Test
  void firstTurnOfLeadIsForcedToUseTool() {
    ToolCallingChatOptions options =
        factory.create(List.of(tool), lead, ToolLoopToolUsePolicy.FORCE_ANY);

    AnthropicChatOptions anthropic = assertInstanceOf(AnthropicChatOptions.class, options);
    assertTrue(anthropic.getToolChoice() != null && anthropic.getToolChoice().isAny());
  }

  @Test
  void optionsStayForcedUntilSendEmailSucceeds() {
    ToolLoopRunState state = stateAfterToolRound("lead", "");
    state.flow().add("lookup_order=ok");

    AnthropicChatOptions forced =
        assertInstanceOf(
            AnthropicChatOptions.class,
            completion.optionsForNextTurn(state, lead, List.of(tool)));
    assertTrue(forced.getToolChoice().isAny());

    state.flow().add("send_email=ok");
    ToolCallingChatOptions free = completion.optionsForNextTurn(state, lead, List.of(tool));
    assertFalse(free instanceof AnthropicChatOptions a && a.getToolChoice() != null);
  }

  @Test
  void textWithoutToolUseBeforeResolutionCutsFlow() {
    ToolLoopRunState state = stateAfterToolRound("lead", "Vou chamar verify_payment agora.");

    assertTrue(completion.stopOnNarratedOrMissingToolUse(state, lead, List.of(tool)));
    assertTrue(state.flow().contains("abort_narrated_or_missing_tool_use"));
  }

  @Test
  void plainFinalTextAfterSendEmailIsAccepted() {
    ToolLoopRunState state =
        stateAfterToolRound("lead", "intent: refund\norder_id: 10005\nresolved: no");
    state.flow().add("send_email=ok");

    assertFalse(completion.stopOnNarratedOrMissingToolUse(state, lead, List.of(tool)));
  }

  @Test
  void narratedFinalTextCutsFlowEvenAfterSendEmail() {
    ToolLoopRunState state = stateAfterToolRound("lead", "Chamada 1: send_email\n```json\n{}\n```");
    state.flow().add("send_email=ok");

    assertTrue(completion.stopOnNarratedOrMissingToolUse(state, lead, List.of(tool)));
  }

  private static ToolLoopRunState stateAfterToolRound(String channel, String text) {
    ToolLoopRunState state = new ToolLoopRunState(channel, 6, new Prompt("caso"));
    state.incrementToolRound();
    state.response(new ChatResponse(List.of(new Generation(new AssistantMessage(text)))));
    return state;
  }
}
