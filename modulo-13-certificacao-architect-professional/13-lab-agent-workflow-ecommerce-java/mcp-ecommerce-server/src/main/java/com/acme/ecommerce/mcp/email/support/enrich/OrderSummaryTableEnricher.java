package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.email.support.enrich.label.OrderStatusLabel;
import com.acme.ecommerce.mcp.email.support.enrich.label.PaymentStatusLabel;
import java.util.Map;

final class OrderSummaryTableEnricher {

  private OrderSummaryTableEnricher() {}

  static void apply(Map<String, Object> vars, Map<String, Object> order) {
    TemplateVarsMutator.putIfBlank(
        vars, "order_status", OrderStatusLabel.humanize(SupportText.text(order.get("status"))));
    TemplateVarsMutator.putIfBlank(
        vars,
        "order_payment_status",
        PaymentStatusLabel.humanize(SupportText.text(order.get("payment_status"))));
    TemplateVarsMutator.putIfBlank(
        vars,
        "order_total",
        OrderMoneyFormat.format(order.get("total_cents"), String.valueOf(order.get("currency"))));
    TemplateVarsMutator.putIfBlank(vars, "order_items_rows", OrderItemsTableHtmlBuilder.buildRows(order));
  }
}