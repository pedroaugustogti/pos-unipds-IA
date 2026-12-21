package com.acme.lab.hooks.policy;

import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hitl.RefundRequest;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.spi.ToolHook;
import com.acme.lab.observability.CaseAuditLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;


/** Paridade {@code sdk/hooks.ts} + {@code pre_refund_gate.mjs} em {@code process_refund}. */
@Component
public class RefundPreToolHook implements ToolHook {

  private final RefundGateService gate;
  private final ObjectMapper objectMapper;
  private final CaseAuditLogger audit;

  public RefundPreToolHook(
      RefundGateService gate, ObjectMapper objectMapper, CaseAuditLogger audit) {
    this.gate = gate;
    this.objectMapper = objectMapper;
    this.audit = audit;
  }

  @Override
  public Optional<String> beforeCall(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    if (!gate.isRefundTool(toolName)) {
      return Optional.empty();
    }
    RefundGateService.GateDecision decision = gate.evaluateFromToolJson(toolInputJson);
    RefundRequest req = parseRequest(toolInputJson);
    if (req != null && context.gateEvents() != null) {
      context.gateEvents().add(gate.toEvent(req, decision));
      gate.logPolicyGate(toolName, req, decision);
      audit.policyGate(toolName, req, decision);
    }
    if (decision.canExecute()) {
      return Optional.empty();
    }
    try {
      return Optional.of(
          objectMapper.writeValueAsString(Map.of("ok", false, "error", decision.message())));
    } catch (Exception e) {
      return Optional.of("{\"ok\":false,\"error\":\"gate_denied\"}");
    }
  }

  private RefundRequest parseRequest(String toolInput) {
    try {
      ProcessRefundToolInput input = objectMapper.readValue(toolInput, ProcessRefundToolInput.class);
      if (input.orderId() == null || input.amountCents() == null) {
        return null;
      }
      String orderId = input.orderId();
      long amount = input.amountCents();
      String reasonId = input.reasonCode() != null ? input.reasonCode() : "customer_request";
      return new RefundRequest(orderId, amount, reasonId, "BRL");
    } catch (Exception e) {
      return null;
    }
  }
}