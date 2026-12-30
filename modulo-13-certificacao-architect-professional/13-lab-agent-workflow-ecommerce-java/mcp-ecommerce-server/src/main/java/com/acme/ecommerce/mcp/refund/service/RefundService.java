package com.acme.ecommerce.mcp.refund.service;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.refund.approval.RefundApprovalService;
import com.acme.ecommerce.mcp.payments.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.payments.repository.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.payments.service.PaymentVerificationService;
import com.acme.ecommerce.mcp.purchase.dto.OrderRef;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.purchase.repository.SalesOrderRepository;
import com.acme.ecommerce.mcp.purchase.service.OrderMcpMapper;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import com.acme.ecommerce.mcp.support.OrderOwnership.OwnershipResult;
import com.acme.ecommerce.mcp.support.OrderOwnership;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reembolso (única porta de movimento de dinheiro do lab). Subgrupo refund.
 * O limiar auto_max_cents continua sendo a barreira: acima dele a tool recusa com hitl_required.
 */
@Service
public class RefundService {

  /**
   * Status brutos reembolsáveis. {@code cod_pending} fica de fora de propósito: pagamento na entrega
   * ainda não recebido não é reembolsado (ver guarda abaixo, que não depende da transação authorize).
   */
  private static final Set<String> REFUNDABLE_RAW =
      Set.of("paid", "stripe_captured", "processing", "partially_refunded");

  private final SalesOrderRepository orders;
  private final PaymentTransactionRepository transactions;
  private final OrderMcpMapper mapper;
  private final AcmeMcpProperties properties;
  private final RefundApprovalService approvals;

  public RefundService(
      SalesOrderRepository orders,
      PaymentTransactionRepository transactions,
      OrderMcpMapper mapper,
      AcmeMcpProperties properties,
      RefundApprovalService approvals) {
    this.orders = orders;
    this.transactions = transactions;
    this.mapper = mapper;
    this.properties = properties;
    this.approvals = approvals;
  }

  @Transactional
  public Map<String, Object> processRefund(
      String orderId,
      String claimantEmail,
      long amountCents,
      String currency,
      String reasonId,
      String idempotencyKey) {
    SalesOrderEntity order =
        orders
            .resolveForUpdate(OrderRef.parse(orderId))
            .orElseThrow(() -> new ToolFailure("Pedido " + orderId + " não encontrado"));
    OwnershipResult ownership =
        OrderOwnership.assertOrderClaimant(order.getCustomerEmail(), claimantEmail);
    if (!ownership.ok()) {
      throw new ToolFailure(ownership.error());
    }
    String orderCurrency = String.valueOf(order.getCurrency()).toUpperCase(Locale.ROOT);
    if (!orderCurrency.equals(currency.toUpperCase(Locale.ROOT))) {
      throw new ToolFailure(
          "Currency mismatch: order=" + order.getCurrency() + " arg=" + currency);
    }
    long totalCents = MoneyUtils.toCents(order.getGrandTotal());
    if (amountCents > totalCents) {
      throw new ToolFailure("amount_cents maior que total do pedido");
    }
    List<PaymentTransactionEntity> txs = transactions.findByOrderIdOrderByIdAsc(order.getId());
    String key =
        idempotencyKey != null && !idempotencyKey.isBlank()
            ? idempotencyKey
            : defaultRefundKey(orderId, reasonId, amountCents);
    Optional<PaymentTransactionEntity> existing =
        txs.stream().filter(t -> key.equals(t.getTransactionId())).findFirst();
    if (existing.isPresent()) {
      return replayRefund(order, existing.get(), reasonId, key);
    }
    List<Map<String, Object>> txMaps = txs.stream().map(mapper::toTxMap).toList();
    String mapped = PaymentVerificationService.mapPaymentStatus(order.getPaymentStatus(), txMaps);
    String rawPay = String.valueOf(order.getPaymentStatus()).toLowerCase(Locale.ROOT);
    // COD ainda não recebido: PaymentVerificationService marca "captured" quando há authorize offline,
    // então a checagem pelo status mapeado não basta; bloqueia pelo status bruto.
    if ("cod_pending".equals(rawPay)) {
      throw new ToolFailure(
          "Refund bloqueado: pagamento na entrega ainda não confirmado (payment_status=cod_pending)");
    }
    if (!REFUNDABLE_RAW.contains(rawPay)
        && !"captured".equals(mapped)
        && !"partially_refunded".equals(mapped)) {
      throw new ToolFailure(
          "Refund bloqueado: payment_status="
              + order.getPaymentStatus()
              + " (mapped="
              + mapped
              + ")");
    }
    long refundedBefore =
        txs.stream()
            .filter(t -> "refund".equalsIgnoreCase(t.getPaymentAction()))
            .mapToLong(t -> MoneyUtils.toCents(t.getAmount()))
            .sum();
    if (refundedBefore + amountCents > totalCents) {
      throw new ToolFailure(
          "saldo reembolsável excedido: total="
              + totalCents
              + " já_reembolsado="
              + refundedBefore
              + " solicitado="
              + amountCents);
    }
    if (refundedBefore + amountCents > properties.autoMaxCents()) {
      // Aprovação humana: consome uma aprovação válida (uso único) ou abre pedido e envia e-mail.
      // Consumo antes da gravação: se a gravação falhar, o rollback não devolve a aprovação (fail-closed).
      if (!approvals.consumeApproval(orderId, claimantEmail, amountCents, currency, reasonId)) {
        RefundApprovalService.Outcome pending =
            approvals.requestApproval(
                order, txs, orderId, claimantEmail, amountCents, currency, reasonId);
        throw new ToolFailure(
            "hitl_required: amount_cents acima de auto_max_cents ("
                + properties.autoMaxCents()
                + "); approval_request_id="
                + pending.requestId()
                + "; "
                + pending.detail());
      }
    }
    PaymentTransactionEntity refundTx = new PaymentTransactionEntity();
    refundTx.setOrderId(order.getId());
    refundTx.setUuid(UUID.randomUUID());
    refundTx.setTransactionId(key);
    refundTx.setTransactionType("offline");
    refundTx.setAmount(MoneyUtils.fromCents(amountCents));
    refundTx.setPaymentAction("refund");
    refundTx.setAdditionalInformation(
        "{\"source\":\"lab-mcp-process_refund\",\"reason_id\":\""
            + reasonId
            + "\",\"amount_cents\":"
            + amountCents
            + "}");
    refundTx.setCreatedAt(Instant.now());
    refundTx = transactions.save(refundTx);
    if (refundedBefore + amountCents >= totalCents) {
      order.setPaymentStatus("refunded");
    } else {
      order.setPaymentStatus("partially_refunded");
    }
    orders.save(order);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("refund_id", refundTx.getUuid().toString());
    result.put("order_id", order.getOrderNumber());
    result.put("order_uuid", order.getUuid().toString());
    result.put("payment_id", refundTx.getUuid().toString());
    result.put("amount_cents", amountCents);
    result.put("currency", order.getCurrency());
    result.put("reason_id", reasonId);
    result.put("status", "succeeded");
    result.put("payment_status", order.getPaymentStatus());
    result.put("created_at", refundTx.getCreatedAt());
    result.put("replayed", false);
    result.put("idempotency_key", key);
    result.put("decision", "auto");
    return result;
  }

  private Map<String, Object> replayRefund(
      SalesOrderEntity order, PaymentTransactionEntity tx, String reasonId, String key) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("refund_id", tx.getUuid().toString());
    result.put("order_id", order.getOrderNumber());
    result.put("order_uuid", order.getUuid().toString());
    result.put("payment_id", tx.getUuid().toString());
    result.put("amount_cents", MoneyUtils.toCents(tx.getAmount()));
    result.put("currency", order.getCurrency());
    result.put("reason_id", reasonId);
    result.put("status", "succeeded");
    result.put("payment_status", order.getPaymentStatus());
    result.put("created_at", tx.getCreatedAt());
    result.put("replayed", true);
    result.put("idempotency_key", key);
    result.put("decision", "replay");
    return result;
  }

  private String defaultRefundKey(String orderId, String reasonId, long amountCents) {
    return "lab-refund:" + orderId + ":" + reasonId + ":" + amountCents;
  }
}
