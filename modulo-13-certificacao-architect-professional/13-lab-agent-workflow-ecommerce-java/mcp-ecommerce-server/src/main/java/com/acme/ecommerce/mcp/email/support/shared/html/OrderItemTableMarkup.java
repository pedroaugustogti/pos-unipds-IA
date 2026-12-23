package com.acme.ecommerce.mcp.email.support.shared.html;

final class OrderItemTableMarkup {

  static final String ROW_OPEN = "<tr>";
  static final String ROW_CLOSE = "</tr>";
  static final String CELL_CLOSE = "</td>";
  static final String PRODUCT_CELL_OPEN =
      "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;\">";
  static final String QTY_CELL_OPEN =
      "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;text-align:center;width:48px;\">";
  static final String TOTAL_CELL_OPEN =
      "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;text-align:right;white-space:nowrap;\">";

  private OrderItemTableMarkup() {}
}
