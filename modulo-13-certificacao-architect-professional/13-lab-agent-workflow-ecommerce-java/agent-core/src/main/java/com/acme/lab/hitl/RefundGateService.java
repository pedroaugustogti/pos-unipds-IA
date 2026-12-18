package com.acme.lab.hitl;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RefundGateService {

  private static final Logger log = LoggerFactory.getLogger(RefundGateService.class);

  private final LabProperties labProperties;
  private final RefundPolicyService policyService;
  private final ObjectMapper objectMapper;

  public RefundGateService(
      LabProperties labProperties,
      RefundPolicyService policyService,
      ObjectMapper objectMapper) {
    this.labProperties = labProperties;
    this.policyService = policyService;
    this.objectMapper = objectMapper;
  }

  /** canExecute = tool pode rodar; wouldExecute = política permitiria (harness). */
  public record GateDecision(
      boolean canExecute, boolean wouldExecute, String reasonCode, String message) {}

  public record GateEvent(String orderId, long amountCents, boolean canExecute, String reasonCode) {}

  public boolean isRefundTool(String toolName) {
    return toolName != null && toolName.contains("process_refund");
  }

  public GateDecision evaluateRefund(RefundRequest request) {
    RefundGateResult gate = policyService.evaluate(request);
    boolean would = gate.canExecute();
    if (harnessDryRun()) {
      return new GateDecision(
          false, would, gate.reasonCode(), "dry_run: harness não executa refund");
    }
    return new GateDecision(
        would,
        would,
        gate.reasonCode(),
        would
            ? gate.reason()
            : "hitl_required: "
                + gate.reason()
                + ". Peça aprovação humana (--refund-gate-approve).");
  }

  public GateDecision evaluateFromToolJson(String toolInputJson) {
    try {
      Map<String, Object> input =
          objectMapper.readValue(toolInputJson, new TypeReference<>() {});
      String orderId = stringVal(input.get("order_id"));
      long amount = longVal(input.get("amount_cents"));
      String reasonId = stringVal(input.get("reason_id"));
      String currency = stringVal(input.get("currency"));
      if (orderId == null || amount <= 0 || reasonId == null) {
        return new GateDecision(false, false, "invalid_args", "order_id, amount_cents, reason_id obrigatórios");
      }
      return evaluateRefund(new RefundRequest(orderId, amount, reasonId, currency));
    } catch (Exception e) {
      return new GateDecision(false, false, "invalid_args", "tool input inválido: " + e.getMessage());
    }
  }

  public GateEvent toEvent(RefundRequest req, GateDecision decision) {
    return new GateEvent(
        req.orderId(), req.amountCents(), decision.wouldExecute(), decision.reasonCode());
  }

  public void logPolicyGate(String toolName, RefundRequest req, GateDecision decision) {
    log.info(
        "policy_gate tool={} order_id={} amount_cents={} can_execute={} reason_code={}",
        toolName,
        req.orderId(),
        req.amountCents(),
        decision.canExecute(),
        decision.reasonCode());
  }

  private static String stringVal(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private boolean harnessDryRun() {
    if (labProperties.harnessDryRun()) {
      return true;
    }
    String env = System.getenv("HARNESS_DRY_RUN");
    return "1".equals(env) || "true".equalsIgnoreCase(env);
  }

  private static long longVal(Object o) {
    if (o instanceof Number n) {
      return n.longValue();
    }
    if (o == null) {
      return 0;
    }
    try {
      return Long.parseLong(String.valueOf(o));
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}