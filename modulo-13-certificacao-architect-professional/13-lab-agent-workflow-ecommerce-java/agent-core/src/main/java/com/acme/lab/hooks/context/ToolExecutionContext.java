package com.acme.lab.hooks.context;

import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hooks.model.ToolInvocationTrace;
import java.util.ArrayList;
import java.util.List;


/**
 * Contexto por caso/thread para hooks (HITL, send_email, email_id do router).
 *
 * <p>{@code claimantEmail} = From real do e-mail do caso. Quando presente, o hook de send_email só
 * aceita {@code to} igual a esse endereço.
 */
public record ToolExecutionContext(
    String emailId,
    List<RefundGateService.GateEvent> gateEvents,
    ToolInvocationTrace toolTraces,
    String claimantEmail) {

  public ToolExecutionContext {
    gateEvents = gateEvents != null ? gateEvents : List.of();
    toolTraces = toolTraces != null ? toolTraces : ToolInvocationTrace.disabled();
  }

  public static ToolExecutionContext forLead(List<RefundGateService.GateEvent> gateEvents) {
    return forLead(gateEvents, ToolInvocationTrace.disabled());
  }

  public static ToolExecutionContext forLead(
      List<RefundGateService.GateEvent> gateEvents, ToolInvocationTrace toolTraces) {
    return new ToolExecutionContext(
        null,
        gateEvents != null ? gateEvents : new ArrayList<>(),
        toolTraces != null ? toolTraces : ToolInvocationTrace.disabled(),
        null);
  }

  public static ToolExecutionContext forRouter(String emailId) {
    return new ToolExecutionContext(emailId, new ArrayList<>(), ToolInvocationTrace.enabled(), null);
  }

  public static ToolExecutionContext forSubagent(ToolInvocationTrace toolTraces) {
    return new ToolExecutionContext(
        null, List.of(), toolTraces != null ? toolTraces : ToolInvocationTrace.enabled(), null);
  }

  public static ToolExecutionContext defaults() {
    return new ToolExecutionContext(null, List.of(), ToolInvocationTrace.disabled(), null);
  }

  /**
   * Caso da inbox de e-mail: a aprovação de reembolso acima do limite é feita por e-mail (link
   * assinado) e aplicada pelo MCP, não pelo gate de arquivo da CLI.
   */
  public boolean emailApprovalMode() {
    return emailId != null && !emailId.isBlank();
  }

  /** Mesmo contexto, com o id do e-mail na inbox (email_id dos send_email do caso). */
  public ToolExecutionContext withEmailId(String id) {
    return new ToolExecutionContext(id, gateEvents, toolTraces, claimantEmail);
  }

  /** Mesmo contexto, com o remetente real do caso. */
  public ToolExecutionContext withClaimantEmail(String email) {
    return new ToolExecutionContext(emailId, gateEvents, toolTraces, email);
  }
}
