package com.acme.ecommerce.mcp.email.support.enrich;

import java.util.List;
import java.util.Map;

final class OrderItemsTableHtmlBuilder {

  private OrderItemsTableHtmlBuilder() {}

  @SuppressWarnings("unchecked")
  static String buildRows(Map<String, Object> order) {
    Object raw = order.get("items");
    if (!(raw instanceof List<?> list) || list.isEmpty()) {
      return row("—", "—", "—");
    }
    String currency = String.valueOf(order.get("currency"));
    StringBuilder rows = new StringBuilder();
    for (Object entry : list) {
      if (entry instanceof Map<?, ?> item) {
        rows.append(rowFromItem(item, currency));
      }
    }
    return rows.isEmpty() ? row("—", "—", "—") : rows.toString();
  }

  private static String rowFromItem(Map<?, ?> item, String currency) {
    String name = SupportText.text(item.get("name"));
    Object qty = item.get("qty");
    String qtyText = qty != null ? String.valueOf(qty) : "1";
    String lineTotal =
        item.containsKey("line_total_cents")
            ? OrderMoneyFormat.format(item.get("line_total_cents"), currency)
            : "—";
    return row(name != null ? name : "Item", qtyText, lineTotal);
  }

  private static String row(String product, String qty, String lineTotal) {
    return "<tr>"
        + "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;\">"
        + HtmlEscaper.escape(product)
        + "</td>"
        + "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;text-align:center;width:48px;\">"
        + HtmlEscaper.escape(qty)
        + "</td>"
        + "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;text-align:right;white-space:nowrap;\">"
        + HtmlEscaper.escape(lineTotal)
        + "</td>"
        + "</tr>";
  }
}