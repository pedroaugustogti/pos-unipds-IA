package com.acme.ecommerce.mcp.email.support.shared.html;

import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentCopy;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.support.shared.label.OrderStatusLabel;
import com.acme.ecommerce.mcp.email.support.shared.label.PaymentStatusLabel;
import com.acme.ecommerce.mcp.email.support.shared.label.ShipmentStatusLabel;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderLineItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderContextMessageBuilder {

  private static final int MAX_ITEMS_IN_SUMMARY = 3;

  public String build(OrderDetail order) {
    String items = summarizeItems(order);
    String total = OrderMoneyFormat.format(order.total_cents(), order.currency());
    String status = OrderStatusLabel.humanize(order.status());
    String payment = PaymentStatusLabel.humanize(order.payment_status());
    String shipment = ShipmentStatusLabel.humanize(order.shipment_status());
    return SupportEnrichmentCopy.CONTEXT_PREFIX
        + order.order_number()
        + SupportEnrichmentCopy.CONTEXT_AFTER_ORDER
        + items
        + SupportEnrichmentCopy.CONTEXT_TOTAL
        + total
        + SupportEnrichmentCopy.CONTEXT_ORDER_STATUS
        + status
        + SupportEnrichmentCopy.CONTEXT_PAYMENT
        + payment
        + SupportEnrichmentCopy.CONTEXT_SHIPMENT
        + shipment
        + SupportEnrichmentCopy.CONTEXT_END;
  }

  private static String summarizeItems(OrderDetail order) {
    List<OrderLineItem> items = order.items();
    if (items == null || items.isEmpty()) {
      return SupportEnrichmentCopy.ITEMS_NOT_LISTED;
    }
    StringBuilder sb = new StringBuilder();
    int shown = 0;
    for (OrderLineItem item : items) {
      if (shown > 0) {
        sb.append(SupportEnrichmentCopy.ITEM_SUMMARY_SEPARATOR);
      }
      String name = TemplateText.text(item.name());
      Integer qty = item.qty();
      sb.append(qty != null ? qty : SupportEnrichmentCopy.DEFAULT_QTY)
          .append(SupportEnrichmentCopy.ITEM_QTY_SEPARATOR)
          .append(name != null ? name : SupportEnrichmentCopy.DEFAULT_ITEM_NAME);
      shown++;
      if (shown >= MAX_ITEMS_IN_SUMMARY) {
        if (items.size() > MAX_ITEMS_IN_SUMMARY) {
          sb.append(SupportEnrichmentCopy.EXTRA_ITEMS_PREFIX)
              .append(items.size() - MAX_ITEMS_IN_SUMMARY)
              .append(SupportEnrichmentCopy.EXTRA_ITEMS_SUFFIX);
        }
        break;
      }
    }
    return sb.isEmpty() ? SupportEnrichmentCopy.ITEMS_REGISTERED : sb.toString();
  }
}
