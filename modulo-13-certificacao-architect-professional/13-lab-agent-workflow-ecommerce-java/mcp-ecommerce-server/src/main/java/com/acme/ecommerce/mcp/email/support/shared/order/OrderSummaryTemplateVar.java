package com.acme.ecommerce.mcp.email.support.shared.order;

/** Chaves do resumo do pedido (tabela de status e itens) usadas pelos templates de suporte. */
public final class OrderSummaryTemplateVar {

  public static final String ORDER_STATUS = "order_status";
  public static final String ORDER_PAYMENT_STATUS = "order_payment_status";
  public static final String ORDER_SHIPMENT_STATUS = "order_shipment_status";
  public static final String ORDER_TOTAL = "order_total";
  /** HTML das linhas da tabela de itens; o template usa {@code {{{order_items_rows}}}} (sem escape). */
  public static final String ORDER_ITEMS_ROWS = "order_items_rows";

  private OrderSummaryTemplateVar() {}
}
