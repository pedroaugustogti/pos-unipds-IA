package com.acme.lab.agent.toolloop.prompt;

import com.acme.lab.agent.toolloop.enums.ToolLoopChannel;
import com.acme.lab.agent.toolloop.enums.ToolLoopToolUsePolicy;
import com.acme.lab.agent.ToolLoopLlmOptions;
import com.acme.lab.agent.ToolLoopRequest;
import com.anthropic.models.messages.ToolChoice;
import com.anthropic.models.messages.ToolChoiceAny;
import java.util.List;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;


@Component
public class ToolLoopChatOptionsFactory {

  public ToolCallingChatOptions create(
      List<ToolCallback> tools, ToolLoopRequest request, ToolLoopToolUsePolicy policy) {
    if (shouldForceAny(tools, request, policy)) {
      return anthropicOptions(tools, request, ToolChoice.ofAny(ToolChoiceAny.builder().build()));
    }
    return defaultOptions(tools, request);
  }

  public ToolCallingChatOptions create(List<ToolCallback> tools, ToolLoopRequest request) {
    return create(tools, request, ToolLoopToolUsePolicy.AUTO);
  }

  private static boolean shouldForceAny(
      List<ToolCallback> tools, ToolLoopRequest request, ToolLoopToolUsePolicy policy) {
    return policy == ToolLoopToolUsePolicy.FORCE_ANY
        && isTriageChannel(request.channel())
        && tools != null
        && !tools.isEmpty();
  }

  /** Triagem (router e lead) nunca responde só com texto: tool_use é obrigatório. */
  public static boolean isTriageChannel(String channel) {
    return ToolLoopChannel.ROUTER.logName().equals(channel)
        || ToolLoopChannel.LEAD.logName().equals(channel);
  }

  private static ToolCallingChatOptions defaultOptions(
      List<ToolCallback> tools, ToolLoopRequest request) {
    var builder = ToolCallingChatOptions.builder().toolCallbacks(tools);
    applyLlmOverrides(builder, request.llmOptions());
    return builder.build();
  }

  private static AnthropicChatOptions anthropicOptions(
      List<ToolCallback> tools, ToolLoopRequest request, ToolChoice toolChoice) {
    var builder =
        AnthropicChatOptions.builder()
            .toolCallbacks(tools)
            .toolChoice(toolChoice)
            .disableParallelToolUse(true);
    applyLlmOverrides(builder, request.llmOptions());
    return builder.build();
  }

  private static void applyLlmOverrides(
      ChatOptions.Builder builder, ToolLoopLlmOptions llm) {
    if (llm == null) {
      return;
    }
    if (llm.model() != null && !llm.model().isBlank()) {
      builder.model(llm.model());
    }
    if (llm.maxTokens() != null && llm.maxTokens() > 0) {
      builder.maxTokens(llm.maxTokens());
    }
  }
}