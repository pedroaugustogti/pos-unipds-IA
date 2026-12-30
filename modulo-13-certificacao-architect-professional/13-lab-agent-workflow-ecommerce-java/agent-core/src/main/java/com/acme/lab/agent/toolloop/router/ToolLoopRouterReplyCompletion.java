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

/**
 * Política de triagem do canal router e lead.
 *
 * <ul>
 *   <li>Enquanto não houver {@code send_email} com sucesso, cada turno usa {@code tool_use}
 *       obrigatório ({@code toolChoice=ANY}): o modelo escolhe a tool pelo contexto do e-mail.
 *   <li>Depois do {@code send_email} com sucesso, o turno é livre para a resposta final.
 *   <li>Texto narrado (sem {@code tool_use}) antes da resolução, ou narração no texto final, corta
 *       o fluxo: não há nova chamada ao modelo.
 * </ul>
 */
@Component
public class ToolLoopRouterReplyCompletion {

  private static final Logger log = LoggerFactory.getLogger(ToolLoopRouterReplyCompletion.class);
  private static final long MAX_SEND_EMAIL_FAILURES = 3;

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

  /** Opções do próximo turno: {@code tool_use} obrigatório até o caso ser resolvido por tool. */
  public ToolCallingChatOptions optionsForNextTurn(
      ToolLoopRunState state, ToolLoopRequest request, List<ToolCallback> tools) {
    ToolLoopToolUsePolicy policy =
        isTriageChannel(request) && !isResolvedBySendEmail(state)
            ? ToolLoopToolUsePolicy.FORCE_ANY
            : ToolLoopToolUsePolicy.AUTO;
    return chatOptionsFactory.create(tools, request, policy);
  }

  /**
   * Três falhas de {@code send_email} no caso: encerra o fluxo com erro, em vez de girar com
   * {@code toolChoice=ANY} até o limite de turnos.
   *
   * @return {@code true} se o fluxo deve parar agora
   */
  public boolean stopOnRepeatedSendFailure(ToolLoopRunState state, ToolLoopRequest request) {
    if (!isTriageChannel(request)) {
      return false;
    }
    long fails = state.flow().stream().filter(l -> l.contains("send_email=fail")).count();
    if (fails < MAX_SEND_EMAIL_FAILURES) {
      return false;
    }
    if (state.flow().stream().noneMatch("abort_repeated_send_email_failure"::equals)) {
      state.problems().add(ToolLoopProblemKind.ROUTER_SEND_EMAIL_FAILED.message());
      state.flow().add("abort_repeated_send_email_failure");
      log.warn("{}_workflow_cut send_email_failures={}", state.channel(), fails);
    }
    return true;
  }

  /**
   * Corta o fluxo quando o turno veio sem {@code tool_use} e não é uma resposta final válida: antes
   * da resolução (contrato violado) ou com plano narrado no texto.
   *
   * @return {@code true} se o fluxo deve parar agora
   */
  public boolean stopOnNarratedOrMissingToolUse(
      ToolLoopRunState state, ToolLoopRequest request, List<ToolCallback> tools) {
    if (!isTriageChannel(request) || tools.isEmpty() || state.hasToolCalls()) {
      return false;
    }
    boolean unresolved = !isResolvedBySendEmail(state);
    String text = ChatResponseTexts.assistantText(state.response());
    boolean narrated = !narratedToolPlanDetector.analyze(text).patterns().isEmpty();
    if (!unresolved && !narrated) {
      return false;
    }
    state.problems().add(ToolLoopProblemKind.ROUTER_NARRATED_TOOLS.message());
    state.flow().add("abort_narrated_or_missing_tool_use");
    log.warn(
        "{}_workflow_cut llmTurn={} unresolved={} narrated={}",
        state.channel(),
        state.llmTurnCount(),
        unresolved,
        narrated);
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

  /** Resolvido por tool: {@code send_email} com sucesso no fluxo do caso. */
  static boolean isResolvedBySendEmail(ToolLoopRunState state) {
    return state.flow().stream().anyMatch(line -> line.contains("send_email=ok"));
  }

  private static boolean isTriageChannel(ToolLoopRequest request) {
    return ToolLoopChatOptionsFactory.isTriageChannel(request.channel());
  }

  private static boolean isRouter(ToolLoopRequest request) {
    return ToolLoopChannel.ROUTER.logName().equals(request.channel());
  }

  private static boolean flowHasSuccessfulSendEmail(ToolLoopRunState state) {
    return isResolvedBySendEmail(state);
  }

  private static boolean flowHasFailedSendEmail(ToolLoopRunState state) {
    return state.flow().stream().anyMatch(line -> line.contains("send_email=fail"));
  }

  private static boolean flowHasSuccessfulLookupOrder(ToolLoopRunState state) {
    return state.flow().stream().anyMatch(line -> line.contains("lookup_order=ok"));
  }
}
