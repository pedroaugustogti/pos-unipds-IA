package com.acme.ecommerce.mcp.email.support.shared.order;

import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.support.shared.html.OrderItemsTableHtmlBuilder;
import com.acme.ecommerce.mcp.email.support.shared.label.OrderStatusLabel;
import com.acme.ecommerce.mcp.email.support.shared.label.PaymentStatusLabel;
import com.acme.ecommerce.mcp.email.support.shared.label.ShipmentStatusLabel;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import org.springframework.stereotype.Component;

/** Preenche o resumo do pedido (status, pagamento, envio, total e linhas de itens). */
@Component
public class OrderSummaryTableEnricher {

  private final OrderItemsTableHtmlBuilder itemsTable;

  public OrderSummaryTableEnricher(OrderItemsTableHtmlBuilder itemsTable) {
    this.itemsTable = itemsTable;
  }

  public void apply(TemplateVars vars, OrderDetail order) {
    vars.putIfBlank(OrderSummaryTemplateVar.ORDER_STATUS, OrderStatusLabel.humanize(order.status()));
    vars.putIfBlank(
        OrderSummaryTemplateVar.ORDER_PAYMENT_STATUS,
        PaymentStatusLabel.humanize(order.payment_status()));
    vars.putIfBlank(
        OrderSummaryTemplateVar.ORDER_SHIPMENT_STATUS,
        ShipmentStatusLabel.humanize(order.shipment_status()));
    vars.putIfBlank(
        OrderSummaryTemplateVar.ORDER_TOTAL,
        OrderMoneyFormat.format(order.total_cents(), order.currency()));
    vars.putIfBlank(OrderSummaryTemplateVar.ORDER_ITEMS_ROWS, itemsTable.buildRows(order));
  }
}
