package com.acme.lab.hooks.context;

import com.acme.lab.hooks.model.ToolInvocationTrace;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hooks.model.ToolInvocationTrace;
import java.util.ArrayList;
import java.util.List;


/** Contexto por caso/thread para hooks (HITL, send_email, email_id do router). */
public record ToolExecutionContext(
    String emailId, List<RefundGateService.GateEvent> gateEvents, ToolInvocationTrace toolTraces) {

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
        toolTraces != null ? toolTraces : ToolInvocationTrace.disabled());
  }

  public static ToolExecutionContext forRouter(String emailId) {
    return new ToolExecutionContext(emailId, new ArrayList<>(), ToolInvocationTrace.enabled());
  }

  public static ToolExecutionContext forSubagent(ToolInvocationTrace toolTraces) {
    return new ToolExecutionContext(
        null, List.of(), toolTraces != null ? toolTraces : ToolInvocationTrace.enabled());
  }

  public static ToolExecutionContext defaults() {
    return new ToolExecutionContext(null, List.of(), ToolInvocationTrace.disabled());
  }
}