package com.acme.lab.hitl;

import com.acme.lab.config.LabProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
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
        would ? gate.reason() : "hitl_required: " + gate.reason() + ". " + approvalHint(request));
  }

  /**
   * Comando de aprovação com os args exatos da chamada. O hash da aprovação liga order, valor,
   * motivo e moeda: se o humano digitar outro motivo ou valor, a aprovação não vale.
   */
  static String approvalHint(RefundRequest request) {
    return "Aprovação humana, fora do agente, com estes args exatos: --refund-gate-approve --order "
        + request.orderId()
        + " --amount "
        + request.amountCents()
        + " --reason "
        + request.reasonId()
        + " --currency "
        + request.currency()
        + " --approver <nome>";
  }

  public GateDecision evaluateFromToolJson(String toolInputJson) {
    try {
      return parseRequest(toolInputJson)
          .map(this::evaluateRefund)
          .orElseGet(
              () ->
                  new GateDecision(
                      false,
                      false,
                      "invalid_args",
                      "order_id, amount_cents (inteiro em centavos) e reason_id obrigatórios"));
    } catch (IllegalArgumentException e) {
      return new GateDecision(false, false, "invalid_args", e.getMessage());
    } catch (Exception e) {
      return new GateDecision(false, false, "invalid_args", "tool input inválido: " + e.getMessage());
    }
  }

  /**
   * Lê os args de {@code process_refund} ({@code order_id}, {@code amount_cents}, {@code reason_id},
   * {@code currency}). Vazio se faltar campo ou se o valor não for inteiro positivo em centavos.
   * Fonte única para o gate e para o audit do hook (antes cada um lia campos diferentes).
   *
   * @throws IllegalArgumentException {@code order_id} inválido ({@link RefundOrderId})
   */
  public Optional<RefundRequest> parseRequest(String toolInputJson) throws IOException {
    Map<String, Object> input = objectMapper.readValue(toolInputJson, new TypeReference<>() {});
    String orderId = stringVal(input.get("order_id"));
    long amount = centsVal(input.get("amount_cents"));
    String reasonId = stringVal(input.get("reason_id"));
    String currency = stringVal(input.get("currency"));
    if (orderId == null || amount <= 0 || reasonId == null || reasonId.isBlank()) {
      return Optional.empty();
    }
    return Optional.of(new RefundRequest(orderId, amount, reasonId.trim(), currency));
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

  /** Centavos inteiros. 124.9 (reais) ou "abc" viram 0 (= inválido); nunca truncam. */
  static long centsVal(Object o) {
    if (o == null) {
      return 0;
    }
    try {
      BigDecimal value = new BigDecimal(String.valueOf(o).trim());
      return value.stripTrailingZeros().scale() <= 0 ? value.longValueExact() : 0;
    } catch (NumberFormatException | ArithmeticException e) {
      return 0;
    }
  }
}
