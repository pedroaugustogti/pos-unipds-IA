package com.acme.lab.hooks.policy;

import com.acme.lab.hitl.RefundApprovalStore;
import com.acme.lab.hitl.RefundGateService;
import com.acme.lab.hitl.RefundRequest;
import com.acme.lab.hooks.context.ToolExecutionContext;
import com.acme.lab.hooks.spi.ToolHook;
import com.acme.lab.observability.CaseAuditLogger;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Gate HITL em {@code process_refund} (paridade {@code pre_refund_gate.mjs}).
 *
 * <ul>
 *   <li>{@link #beforeCall}: avalia a política; nega (falha fechada) se não puder executar. Audit e
 *       evento usam os mesmos args que a decisão ({@link RefundGateService#parseRequest}).
 *   <li>{@link #afterCall}: se o refund foi executado, marca a aprovação como usada (uso único).
 * </ul>
 */
@Component
public class RefundPreToolHook implements ToolHook {

  private static final Logger log = LoggerFactory.getLogger(RefundPreToolHook.class);

  private final RefundGateService gate;
  private final RefundApprovalStore approvals;
  private final ObjectMapper objectMapper;
  private final CaseAuditLogger audit;

  public RefundPreToolHook(
      RefundGateService gate,
      RefundApprovalStore approvals,
      ObjectMapper objectMapper,
      CaseAuditLogger audit) {
    this.gate = gate;
    this.approvals = approvals;
    this.objectMapper = objectMapper;
    this.audit = audit;
  }

  @Override
  public Optional<String> beforeCall(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    if (!gate.isRefundTool(toolName)) {
      return Optional.empty();
    }
    if (context.emailApprovalMode()) {
      // Caso de e-mail: o MCP aplica o limite, a aprovação por e-mail e o consumo do uso único.
      log.info("refund_gate_delegated_to_mcp tool={} emailId={}", toolName, context.emailId());
      return Optional.empty();
    }
    RefundGateService.GateDecision decision = gate.evaluateFromToolJson(toolInputJson);
    parseRequest(toolInputJson)
        .ifPresent(
            req -> {
              if (context.gateEvents() != null) {
                context.gateEvents().add(gate.toEvent(req, decision));
              }
              gate.logPolicyGate(toolName, req, decision);
              audit.policyGate(toolName, req, decision);
            });
    if (decision.canExecute()) {
      return Optional.empty();
    }
    if ("invalid_args".equals(decision.reasonCode())) {
      // sem RefundRequest válido não há audit de policy_gate; registrar a negativa mesmo assim
      log.warn("policy_gate_denied tool={} reason_code=invalid_args msg={}", toolName, decision.message());
    }
    return Optional.of(denial(decision.message()));
  }

  @Override
  public String afterCall(
      String toolName, String toolInputJson, String result, ToolExecutionContext context) {
    if (!gate.isRefundTool(toolName) || context.emailApprovalMode()) {
      return result;
    }
    Optional<String> refundId = executedRefundId(result);
    if (refundId.isEmpty()) {
      return result;
    }
    parseRequest(toolInputJson)
        .ifPresent(
            req -> {
              try {
                if (approvals.markConsumed(req, refundId.get())) {
                  log.info(
                      "approval_consumed order_id={} amount_cents={} refund_id={}",
                      req.orderId(),
                      req.amountCents(),
                      refundId.get());
                }
              } catch (Exception e) {
                // O refund já aconteceu; não esconder o resultado. Log para conciliação manual.
                log.error(
                    "approval_consume_failed order_id={} refund_id={} err={}",
                    req.orderId(),
                    refundId.get(),
                    e.getMessage());
              }
            });
    return result;
  }

  /** {@code refund_id} de um resultado com {@code status=succeeded}; vazio em erro ou replay. */
  Optional<String> executedRefundId(String result) {
    if (result == null || result.isBlank()) {
      return Optional.empty();
    }
    try {
      JsonNode node = unwrap(objectMapper.readTree(result));
      if (!"succeeded".equals(node.path("status").asText())
          || node.path("replayed").asBoolean(false)) {
        return Optional.empty();
      }
      String refundId = node.path("refund_id").asText("");
      return refundId.isBlank() ? Optional.empty() : Optional.of(refundId);
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  /** Aceita JSON direto, texto com JSON, ou conteúdo MCP ({@code [{"text": "..."}]} / {@code {"content": [...]}}). */
  private JsonNode unwrap(JsonNode node) throws Exception {
    for (int depth = 0; depth < 4; depth++) {
      if (node.isTextual()) {
        node = objectMapper.readTree(node.asText());
      } else if (node.isObject() && node.path("content").isArray()) {
        node = node.path("content");
      } else if (node.isArray() && !node.isEmpty()) {
        JsonNode first = node.get(0);
        node = first.has("text") ? first.get("text") : first;
      } else {
        return node;
      }
    }
    return node;
  }

  private Optional<RefundRequest> parseRequest(String toolInputJson) {
    try {
      return gate.parseRequest(toolInputJson);
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  private String denial(String message) {
    try {
      return objectMapper.writeValueAsString(Map.of("ok", false, "error", message));
    } catch (Exception e) {
      return "{\"ok\":false,\"error\":\"gate_denied\"}";
    }
  }
}
