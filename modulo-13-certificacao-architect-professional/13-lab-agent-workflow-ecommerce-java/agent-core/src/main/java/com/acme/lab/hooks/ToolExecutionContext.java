package com.acme.lab.hooks;

import com.acme.lab.hitl.RefundGateService;
import java.util.ArrayList;
import java.util.List;

/** Contexto por caso/thread para hooks (HITL, send_email, inbound.live). */
public record ToolExecutionContext(
    Boolean inboundLive,
    String emailId,
    List<RefundGateService.GateEvent> gateEvents,
    ToolInvocationTrace toolTraces) {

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
        true,
        null,
        gateEvents != null ? gateEvents : new ArrayList<>(),
        toolTraces != null ? toolTraces : ToolInvocationTrace.disabled());
  }

  public static ToolExecutionContext forRouter(boolean inboundLive, String emailId) {
    return new ToolExecutionContext(inboundLive, emailId, new ArrayList<>(), ToolInvocationTrace.enabled());
  }

  public static ToolExecutionContext forSubagent(ToolInvocationTrace toolTraces) {
    return new ToolExecutionContext(
        true, null, List.of(), toolTraces != null ? toolTraces : ToolInvocationTrace.enabled());
  }

  public static ToolExecutionContext defaults() {
    return new ToolExecutionContext(true, null, List.of(), ToolInvocationTrace.disabled());
  }
}