package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.domain.EvershopOrderService.ToolFailure;
import com.acme.ecommerce.mcp.email.support.enrich.label.PaymentStatusLabel;
import java.util.Map;
import java.util.Optional;

final class PaymentSnapshotResolver {

  private PaymentSnapshotResolver() {}

  record Snapshot(
      String statusLabel, String amount, String transactionId, String methodLabel) {}

  static Snapshot resolve(SupportEnrichmentContext ctx) {
    return fromVerify(ctx).orElseGet(() -> fromOrder(ctx));
  }

  private static Optional<Snapshot> fromVerify(SupportEnrichmentContext ctx) {
    if (ctx.claimantEmail().isBlank()) {
      return Optional.empty();
    }
    try {
      Map<String, Object> payment =
          ctx.orders().verifyPayment(ctx.orderRef(), ctx.claimantEmail());
      return Optional.of(
          new Snapshot(
              PaymentStatusLabel.humanize((String) payment.get("status")),
              OrderMoneyFormat.format(payment.get("amount_cents"), String.valueOf(payment.get("currency"))),
              SupportText.text(payment.get("transaction_id")),
              paymentMethodLabel(ctx.order())));
    } catch (ToolFailure ignored) {
      return Optional.empty();
    }
  }

  private static Snapshot fromOrder(SupportEnrichmentContext ctx) {
    Map<String, Object> order = ctx.order();
    return new Snapshot(
        PaymentStatusLabel.humanize(SupportText.text(order.get("payment_status"))),
        OrderMoneyFormat.format(order.get("total_cents"), ctx.currency()),
        null,
        paymentMethodLabel(order));
  }

  private static String paymentMethodLabel(Map<String, Object> order) {
    return Optional.ofNullable(SupportText.text(order.get("payment_method_name")))
        .orElseGet(() -> SupportText.text(order.get("payment_method")));
  }
}