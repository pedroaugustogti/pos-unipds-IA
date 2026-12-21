package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.email.support.enrich.label.OrderStatusLabel;
import com.acme.ecommerce.mcp.email.support.enrich.label.PaymentStatusLabel;
import com.acme.ecommerce.mcp.email.support.enrich.label.ShipmentStatusLabel;
import java.util.List;
import java.util.Map;

final class OrderContextMessageBuilder {

  private static final int MAX_ITEMS_IN_SUMMARY = 3;

  private OrderContextMessageBuilder() {}

  static String build(Map<String, Object> order) {
    String items = summarizeItems(order);
    String total = OrderMoneyFormat.format(order.get("total_cents"), String.valueOf(order.get("currency")));
    String status = OrderStatusLabel.humanize(SupportText.text(order.get("status")));
    String payment = PaymentStatusLabel.humanize(SupportText.text(order.get("payment_status")));
    String shipment = ShipmentStatusLabel.humanize(SupportText.text(order.get("shipment_status")));
    return "Consultamos o pedido "
        + order.get("order_number")
        + ": "
        + items
        + ". Valor total "
        + total
        + ". Status do pedido: "
        + status
        + "; pagamento: "
        + payment
        + "; envio: "
        + shipment
        + ".";
  }

  @SuppressWarnings("unchecked")
  private static String summarizeItems(Map<String, Object> order) {
    Object raw = order.get("items");
    if (!(raw instanceof List<?> list) || list.isEmpty()) {
      return "sem itens listados no sistema";
    }
    StringBuilder sb = new StringBuilder();
    int shown = 0;
    for (Object row : list) {
      if (!(row instanceof Map<?, ?> item)) {
        continue;
      }
      if (shown > 0) {
        sb.append("; ");
      }
      String name = SupportText.text(item.get("name"));
      Object qty = item.get("qty");
      sb.append(qty != null ? qty : "1").append("× ").append(name != null ? name : "item");
      shown++;
      if (shown >= MAX_ITEMS_IN_SUMMARY) {
        if (list.size() > MAX_ITEMS_IN_SUMMARY) {
          sb.append(" (+").append(list.size() - MAX_ITEMS_IN_SUMMARY).append(" itens)");
        }
        break;
      }
    }
    return sb.isEmpty() ? "itens do pedido registrados" : sb.toString();
  }
}