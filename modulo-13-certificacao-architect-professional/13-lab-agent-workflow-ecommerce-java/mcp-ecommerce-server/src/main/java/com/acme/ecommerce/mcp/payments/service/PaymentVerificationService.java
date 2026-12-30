package com.acme.ecommerce.mcp.payments.service;

import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.PaymentTransaction;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.PaymentVerification;
import com.acme.ecommerce.mcp.purchase.service.PurchaseOrderService;
import com.acme.ecommerce.mcp.support.OrderOwnership.OwnershipResult;
import com.acme.ecommerce.mcp.support.OrderOwnership;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Verificação de pagamento (somente leitura). Subgrupo payments. */
@Service
public class PaymentVerificationService {

  private final PurchaseOrderService purchase;

  public PaymentVerificationService(PurchaseOrderService purchase) {
    this.purchase = purchase;
  }

  public Map<String, Object> verifyPayment(String orderId, String claimantEmail) {
    return verifyPaymentView(orderId, claimantEmail).toToolMap();
  }

  public PaymentVerification verifyPaymentView(String orderId, String claimantEmail) {
    OrderDetail order =
        purchase
            .findOrderDetail(orderId)
            .orElseThrow(() -> new ToolFailure("Pedido " + orderId + " não encontrado"));
    OwnershipResult ownership =
        OrderOwnership.assertOrderClaimant(order.customer_email(), claimantEmail);
    if (!ownership.ok()) {
      throw new ToolFailure(ownership.error());
    }
    List<PaymentTransaction> txs = order.transactions();
    List<Map<String, Object>> txMaps = txs.stream().map(PaymentTransaction::toToolMap).toList();
    PaymentTransaction primary = findPrimaryTransaction(txs);
    return new PaymentVerification(
        primary != null ? primary.id() : order.uuid(),
        order.order_number(),
        order.uuid(),
        mapPaymentStatus(order.payment_status(), txMaps),
        order.total_cents(),
        order.currency(),
        order.payment_method(),
        order.payment_method_name(),
        order.payment_status(),
        primary != null ? primary.transaction_id() : null,
        txs);
  }

  /** Mapeia o status bruto do pedido para o status de pagamento usado pelas tools. */
  public static String mapPaymentStatus(String paymentStatus, List<Map<String, Object>> txs) {
    String raw = String.valueOf(paymentStatus == null ? "" : paymentStatus).toLowerCase(Locale.ROOT);
    // Pedido Stripe usa os nomes da loja (stripe_refunded / stripe_partial_refunded); internamente vira o mesmo status.
    if ("refunded".equals(raw) || "stripe_refunded".equals(raw)) {
      return "refunded";
    }
    if ("partially_refunded".equals(raw) || "stripe_partial_refunded".equals(raw)) {
      return "partially_refunded";
    }
    if ("failed".equals(raw) || "canceled".equals(raw) || "cancelled".equals(raw)) {
      return "failed";
    }
    // "stripe_captured" = pagamento Stripe aprovado e capturado: conclusão do pagamento.
    if ("paid".equals(raw) || "stripe_captured".equals(raw)) {
      return "captured";
    }
    if ("cod_pending".equals(raw)) {
      // COD só vira pago quando o dinheiro é recebido. A transação authorize offline (criada na
      // compra) não conta como captura.
      return "pending";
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

  private static PaymentTransaction findPrimaryTransaction(List<PaymentTransaction> txs) {
    return txs.stream()
        .filter(t -> isCaptureOrAuthorize(t.action()))
        .findFirst()
        .orElse(txs.isEmpty() ? null : txs.getFirst());
  }

  private static boolean isCaptureOrAuthorize(String action) {
    if (action == null) {
      return false;
    }
    String normalized = action.toLowerCase(Locale.ROOT);
    return "capture".equals(normalized) || "authorize".equals(normalized);
  }
}
