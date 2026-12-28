package com.acme.ecommerce.mcp.email.support.shared.html;

import com.acme.ecommerce.mcp.email.common.format.TemplateText;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentCopy;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderLineItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderItemsTableHtmlBuilder {

  public String buildRows(OrderDetail order) {
    List<OrderLineItem> items = order.items();
    if (items == null || items.isEmpty()) {
      return row(
          SupportEnrichmentCopy.EMPTY_CELL,
          SupportEnrichmentCopy.EMPTY_CELL,
          SupportEnrichmentCopy.EMPTY_CELL);
    }
    StringBuilder rows = new StringBuilder();
    for (OrderLineItem item : items) {
      rows.append(rowFromItem(item, order.currency()));
    }
    return rows.isEmpty()
        ? row(
            SupportEnrichmentCopy.EMPTY_CELL,
            SupportEnrichmentCopy.EMPTY_CELL,
            SupportEnrichmentCopy.EMPTY_CELL)
        : rows.toString();
  }

  private static String rowFromItem(OrderLineItem item, String currency) {
    String name = TemplateText.text(item.name());
    String qtyText =
        item.qty() != null ? String.valueOf(item.qty()) : SupportEnrichmentCopy.DEFAULT_QTY;
    String lineTotal = OrderMoneyFormat.format(item.line_total_cents(), currency);
    return row(
        name != null ? name : SupportEnrichmentCopy.DEFAULT_TABLE_ITEM_NAME, qtyText, lineTotal);
  }

  private static String row(String product, String qty, String lineTotal) {
    return OrderItemTableMarkup.ROW_OPEN
        + OrderItemTableMarkup.PRODUCT_CELL_OPEN
        + HtmlEscaper.escape(product)
        + OrderItemTableMarkup.CELL_CLOSE
        + OrderItemTableMarkup.QTY_CELL_OPEN
        + HtmlEscaper.escape(qty)
        + OrderItemTableMarkup.CELL_CLOSE
        + OrderItemTableMarkup.TOTAL_CELL_OPEN
        + HtmlEscaper.escape(lineTotal)
        + OrderItemTableMarkup.CELL_CLOSE
        + OrderItemTableMarkup.ROW_CLOSE;
  }
}
