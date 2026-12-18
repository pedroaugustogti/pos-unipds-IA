package com.acme.ecommerce.mcp.domain;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.persistence.CustomerRepository;
import com.acme.ecommerce.mcp.persistence.OrderItemRepository;
import com.acme.ecommerce.mcp.persistence.OrderRef;
import com.acme.ecommerce.mcp.persistence.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.persistence.SalesOrderRepository;
import com.acme.ecommerce.mcp.persistence.entity.CustomerEntity;
import com.acme.ecommerce.mcp.persistence.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.persistence.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import com.acme.ecommerce.mcp.support.OrderOwnership;
import com.acme.ecommerce.mcp.support.OrderOwnership.OwnershipResult;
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

@Service
public class EvershopOrderService {

  private static final Set<String> REFUNDABLE_RAW =
      Set.of("paid", "cod_pending", "processing", "partially_refunded");

  private final CustomerRepository customers;
  private final SalesOrderRepository orders;
  private final OrderItemRepository orderItems;
  private final PaymentTransactionRepository transactions;
  private final OrderMcpMapper mapper;
  private final AcmeMcpProperties properties;

  public EvershopOrderService(
      CustomerRepository customers,
      SalesOrderRepository orders,
      OrderItemRepository orderItems,
      PaymentTransactionRepository transactions,
      OrderMcpMapper mapper,
      AcmeMcpProperties properties) {
    this.customers = customers;
    this.orders = orders;
    this.orderItems = orderItems;
    this.transactions = transactions;
    this.mapper = mapper;
    this.properties = properties;
  }

  public Map<String, Object> lookupCustomer(String claimantEmail, String customerId) {
    String claim = OrderOwnership.normalizeEmail(claimantEmail);
    CustomerEntity customer =
        customerId != null && !customerId.isBlank()
            ? customers.findById(parseEverShopCustomerId(customerId)).orElse(null)
            : customers.findByEmailKey(claim).orElse(null);
    if (customer == null) {
      throw new ToolFailure("Cliente não encontrado para este e-mail");
    }
    if (!OrderOwnership.normalizeEmail(customer.getEmail()).equals(claim)) {
      throw new ToolFailure(
          "ownership_mismatch: o e-mail do solicitante não corresponde ao cadastro");
    }
    return mapper.toCustomerLookup(customer);
  }

  public Map<String, Object> lookupOrder(String orderId, String claimantEmail) {
    Map<String, Object> order = requireOrder(orderId);
    OwnershipResult ownership =
        OrderOwnership.assertOrderClaimant((String) order.get("customer_email"), claimantEmail);
    if (!ownership.ok()) {
      throw new ToolFailure(ownership.error());
    }
    return order;
  }

  @SuppressWarnings("unchecked")
  public Map<String, Object> verifyPayment(String orderId, String claimantEmail) {
    Map<String, Object> order = requireOrder(orderId);
    OwnershipResult ownership =
        OrderOwnership.assertOrderClaimant((String) order.get("customer_email"), claimantEmail);
    if (!ownership.ok()) {
      throw new ToolFailure(ownership.error());
    }
    List<Map<String, Object>> txs = (List<Map<String, Object>>) order.get("transactions");
    String mapped = mapPaymentStatus((String) order.get("payment_status"), txs);
    Map<String, Object> primary = findPrimaryTx(txs);

    Map<String, Object> payment = new LinkedHashMap<>();
    payment.put("id", primary != null ? primary.get("id") : order.get("uuid"));
    payment.put("order_id", order.get("order_number"));
    payment.put("order_uuid", order.get("uuid"));
    payment.put("status", mapped);
    payment.put("amount_cents", order.get("total_cents"));
    payment.put("currency", order.get("currency"));
    payment.put("method", order.get("payment_method"));
    payment.put("method_name", order.get("payment_method_name"));
    payment.put("payment_status_raw", order.get("payment_status"));
    payment.put("transaction_id", primary != null ? primary.get("transaction_id") : null);
    payment.put("transactions", txs);
    return payment;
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
    String mapped = mapPaymentStatus(order.getPaymentStatus(), txMaps);
    String rawPay = String.valueOf(order.getPaymentStatus()).toLowerCase(Locale.ROOT);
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
      throw new ToolFailure(
          "hitl_required: amount_cents acima de auto_max_cents (" + properties.autoMaxCents() + ")");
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

  private Map<String, Object> requireOrder(String orderRef) {
    return findOrder(orderRef).orElseThrow(() -> new ToolFailure("Pedido " + orderRef + " não encontrado"));
  }

  public Optional<Map<String, Object>> findOrder(String orderRef) {
    OrderRef ref = OrderRef.parse(orderRef);
    if (ref.isBlank()) {
      return Optional.empty();
    }
    return orders
        .resolve(ref)
        .map(
            order ->
                mapper.toOrderDto(
                    order,
                    orderItems.findByOrderIdOrderByIdAsc(order.getId()),
                    transactions.findByOrderIdOrderByIdAsc(order.getId())));
  }

  private static Integer parseEverShopCustomerId(String customerId) {
    try {
      return Integer.valueOf(customerId.trim());
    } catch (NumberFormatException ex) {
      throw new ToolFailure("customer_id deve ser o customer_id numérico EverShop");
    }
  }

  private static Map<String, Object> findPrimaryTx(List<Map<String, Object>> txs) {
    return txs.stream()
        .filter(
            t -> {
              String action = String.valueOf(t.get("action")).toLowerCase(Locale.ROOT);
              return "capture".equals(action) || "authorize".equals(action);
            })
        .findFirst()
        .orElse(txs.isEmpty() ? null : txs.getFirst());
  }

  private static String mapPaymentStatus(String paymentStatus, List<Map<String, Object>> txs) {
    String raw = String.valueOf(paymentStatus == null ? "" : paymentStatus).toLowerCase(Locale.ROOT);
    if ("refunded".equals(raw)) {
      return "refunded";
    }
    if ("partially_refunded".equals(raw)) {
      return "partially_refunded";
    }
    if ("failed".equals(raw) || "canceled".equals(raw) || "cancelled".equals(raw)) {
      return "failed";
    }
    if ("paid".equals(raw)) {
      return "captured";
    }
    if ("cod_pending".equals(raw)) {
      boolean hasAuth =
          txs.stream()
              .anyMatch(
                  t ->
                      "authorize"
                          .equalsIgnoreCase(String.valueOf(t.get("action"))));
      return hasAuth ? "captured" : "pending";
    }
    if ("processing".equals(raw) || "pending".equals(raw)) {
      return "pending";
    }
    boolean hasCapture =
        txs.stream()
            .anyMatch(
                t -> {
                  String a = String.valueOf(t.get("action")).toLowerCase(Locale.ROOT);
                  return "capture".equals(a) || "authorize".equals(a);
                });
    if (hasCapture) {
      return "captured";
    }
    return raw.isEmpty() ? "unknown" : raw;
  }

  public static class ToolFailure extends RuntimeException {
    public ToolFailure(String message) {
      super(message);
    }
  }
}