package com.acme.ecommerce.mcp.email.support.payment;

import com.acme.ecommerce.mcp.domain.EvershopOrderService;
import com.acme.ecommerce.mcp.domain.EvershopOrderService.ToolFailure;
import com.acme.ecommerce.mcp.domain.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.domain.OrderToolViews.PaymentVerification;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentContext;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import com.acme.ecommerce.mcp.email.support.shared.label.PaymentStatusLabel;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class PaymentSnapshotResolver {

  private final EvershopOrderService orders;

  public PaymentSnapshotResolver(EvershopOrderService orders) {
    this.orders = orders;
  }

  public record Snapshot(
      String statusLabel, String amount, String transactionId, String methodLabel) {}

  public Snapshot resolve(SupportEnrichmentContext ctx) {
    return fromVerify(ctx).orElseGet(() -> fromOrder(ctx));
  }

  private Optional<Snapshot> fromVerify(SupportEnrichmentContext ctx) {
    if (ctx.claimantEmail().isBlank()) {
      return Optional.empty();
    }
    try {
      PaymentVerification payment =
          orders.verifyPaymentView(ctx.orderRef(), ctx.claimantEmail());
      return Optional.of(
          new Snapshot(
              PaymentStatusLabel.humanize(payment.status()),
              OrderMoneyFormat.format(payment.amount_cents(), payment.currency()),
              TemplateText.text(payment.transaction_id()),
              paymentMethodLabel(ctx.order())));
    } catch (ToolFailure ignored) {
      return Optional.empty();
    }
  }

  private static Snapshot fromOrder(SupportEnrichmentContext ctx) {
    OrderDetail order = ctx.order();
    return new Snapshot(
        PaymentStatusLabel.humanize(order.payment_status()),
        OrderMoneyFormat.format(order.total_cents(), ctx.currency()),
        null,
        paymentMethodLabel(order));
  }

  private static String paymentMethodLabel(OrderDetail order) {
    return Optional.ofNullable(TemplateText.text(order.payment_method_name()))
        .orElseGet(() -> TemplateText.text(order.payment_method()));
  }
}
