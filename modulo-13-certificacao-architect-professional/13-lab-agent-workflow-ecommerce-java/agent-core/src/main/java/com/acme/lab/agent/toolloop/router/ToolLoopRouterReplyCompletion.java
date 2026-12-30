package com.acme.lab.agent.toolloop.router;

import com.acme.lab.agent.toolloop.enums.ToolLoopChannel;
import com.acme.lab.agent.toolloop.enums.ToolLoopProblemKind;
import com.acme.lab.agent.toolloop.enums.ToolLoopToolUsePolicy;
import com.acme.lab.agent.toolloop.llm.ToolLoopLlmCaller;
import com.acme.lab.agent.toolloop.observe.NarratedToolPlanDetector;
import com.acme.lab.agent.toolloop.prompt.ToolLoopChatOptionsFactory;
import com.acme.lab.agent.toolloop.support.ChatResponseTexts;
import com.acme.lab.agent.toolloop.ToolLoopRunState;
import com.acme.lab.agent.ToolLoopRequest;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;


/** Correções pós-LLM só no canal router (tool_use nativo + {@code send_email} após lookup). */
@Component
public class ToolLoopRouterReplyCompletion {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopRouterReplyCompletion.class);
  private static final long MAX_NARRATED_NUDGES = 2;

  static final String NARRATION_NUDGE =
      "STOP: texto/markdown NÃO executa MCP. Use SOMENTE tool calling nativo (tool_use). "
          + "Sem \"Chamada 1\", sem ```, sem plano em texto. Execute agora a próxima tool do fluxo "
          + "com os argumentos do JSON; a resposta final em texto só vem depois que as tools rodarem.";

  static final String NUDGE =
      "lookup_order já rodou. OBRIGATÓRIO: send_email via tool_use nativo (sem <invoke>/XML/texto): "
          + "to=from, template do fluxo do intent no system prompt (refund → support-refund; "
          + "pedido/entrega → support-delivery), email_id=eid, idempotency_key único, "
          + "template_vars JSON com case_id=<eid>, order_number do lookup e as chaves do fluxo. "
          + "Sem send_email ok:true o caso NÃO está resolvido.";

  private final ToolLoopChatOptionsFactory chatOptionsFactory;
  private final ToolLoopLlmCaller llmCaller;
  private final NarratedToolPlanDetector narratedToolPlanDetector;

  public ToolLoopRouterReplyCompletion(
      ToolLoopChatOptionsFactory chatOptionsFactory,
      ToolLoopLlmCaller llmCaller,
      NarratedToolPlanDetector narratedToolPlanDetector) {
    this.chatOptionsFactory = chatOptionsFactory;
    this.llmCaller = llmCaller;
    this.narratedToolPlanDetector = narratedToolPlanDetector;
  }

  /**
   * Turno posterior às tools que volta só com plano narrado (markdown, "Chamada N", XML) e sem
   * {@code tool_use}: re-chama o LLM com {@code toolChoice=ANY}. Limite de 2 correções por caso.
   *
   * @return {@code true} se um novo turno LLM foi disparado
   */
  public boolean recoverNarratedPlanAfterTools(
      ToolLoopRunState state, ToolLoopRequest request, List<ToolCallback> tools) {
    if (!isTriageChannel(request) || tools.isEmpty() || state.hasToolCalls() || state.toolRounds() == 0) {
      return false;
    }
    String text = ChatResponseTexts.assistantText(state.response());
    if (narratedToolPlanDetector.analyze(text).patterns().isEmpty()) {
      return false;
    }
    long nudges =
        state.flow().stream().filter(line -> line.startsWith("recovery_narrated_nudge")).count();
    if (nudges >= MAX_NARRATED_NUDGES) {
      return false;
    }
    state.problems().add(ToolLoopProblemKind.ROUTER_NARRATED_TOOLS.message());
    state.flow().add("recovery_narrated_nudge#" + (nudges + 1));
    log.warn(
        "{}_narrated_plan_after_tools llmTurn={} retrying_with toolChoice=ANY",
        state.channel(),
        state.llmTurnCount());
    nudgeLlm(state, request, tools, NARRATION_NUDGE);
    return true;
  }

  /**
   * 1º turno sem {@code tool_use} nativo (só prosa) — re-chama LLM com {@code toolChoice=ANY}.
   * Vale para router e lead.
   *
   * @return {@code true} se um novo turno LLM foi disparado
   */
  public boolean recoverMissingNativeToolUse(
      ToolLoopRunState state, ToolLoopRequest request, List<ToolCallback> tools) {
    if (!isTriageChannel(request) || tools.isEmpty() || state.hasToolCalls() || state.toolRounds() > 0) {
      return false;
    }
    if (state.flow().stream().anyMatch("recovery_nudge_force_any"::equals)) {
      return false;
    }
    if (state.problems().stream().anyMatch(ToolLoopProblemKind.ROUTER_NARRATED_TOOLS::matches)) {
      return false;
    }
    state.problems().add(ToolLoopProblemKind.ROUTER_NARRATED_TOOLS.message());
    state.flow().add("recovery_nudge_force_any");
    log.warn(
        "{}_tool_calls_missing_narration_detected llmTurn={} retrying_with toolChoice=ANY",
        state.channel(),
        state.llmTurnCount());

    nudgeLlm(state, request, tools, NARRATION_NUDGE);
    return true;
  }

  /**
   * @return {@code true} se um novo turno LLM foi disparado (pode haver {@code tool_use} pendente)
   */
  public boolean ensureSendEmailIfNeeded(
      ToolLoopRunState state,
      ToolLoopRequest request,
      List<ToolCallback> tools,
      ToolCallingChatOptions autoOptions) {
    if (!isRouter(request) || tools.isEmpty()) {
      return false;
    }
    if (flowHasSuccessfulSendEmail(state) || !flowHasSuccessfulLookupOrder(state)) {
      return false;
    }
    long nudges =
        state.flow().stream().filter(line -> line.startsWith("recovery_send_email_nudge")).count();
    if (nudges >= 2) {
      return false;
    }
    if (flowHasFailedSendEmail(state)) {
      state.problems().add(ToolLoopProblemKind.ROUTER_SEND_EMAIL_FAILED.message());
      log.warn(
          "{}_send_email_failed after lookup_order — nudging retry with template_vars",
          state.channel());
    } else {
      state.problems().add(ToolLoopProblemKind.ROUTER_MISSING_SEND_EMAIL.message());
      log.warn(
          "{}_send_email_missing after lookup_order — nudging model to call send_email",
          state.channel());
    }
    state.flow().add("recovery_send_email_nudge#" + (nudges + 1));

    nudgeLlm(state, request, tools, NUDGE);
    return true;
  }

  private void nudgeLlm(
      ToolLoopRunState state,
      ToolLoopRequest request,
      List<ToolCallback> tools,
      String userText) {
    List<Message> messages = new ArrayList<>(state.prompt().getInstructions());
    messages.add(new UserMessage(userText));
    ToolCallingChatOptions forced =
        chatOptionsFactory.create(tools, request, ToolLoopToolUsePolicy.FORCE_ANY);
    state.prompt(new Prompt(messages, forced));
    llmCaller.callAndAudit(state);
  }

  private static boolean isRouter(ToolLoopRequest request) {
    return ToolLoopChannel.ROUTER.logName().equals(request.channel());
  }

  private static boolean isTriageChannel(ToolLoopRequest request) {
    return ToolLoopChatOptionsFactory.isTriageChannel(request.channel());
  }

  private static boolean flowHasSuccessfulSendEmail(ToolLoopRunState state) {
    return state.flow().stream().anyMatch(line -> line.contains("send_email=ok"));
  }

  private static boolean flowHasFailedSendEmail(ToolLoopRunState state) {
    return state.flow().stream().anyMatch(line -> line.contains("send_email=fail"));
  }

  private static boolean flowHasSuccessfulLookupOrder(ToolLoopRunState state) {
    return state.flow().stream().anyMatch(line -> line.contains("lookup_order=ok"));
  }
}