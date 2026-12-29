package com.acme.ecommerce.mcp.email.typed.shared;

import java.util.Map;
import java.util.Objects;

/**
 * Bloco "resumo do pedido" de um template: status, pagamento, envio, total e as linhas HTML da
 * tabela de itens (única parte sem escape).
 */
public record OrderSummaryParams(
    String orderStatus,
    String paymentStatus,
    String shipmentStatus,
    String total,
    String itemsRowsHtml) {

  public OrderSummaryParams {
    orderStatus = Objects.toString(orderStatus, "");
    paymentStatus = Objects.toString(paymentStatus, "");
    shipmentStatus = Objects.toString(shipmentStatus, "");
    total = Objects.toString(total, "");
    itemsRowsHtml = Objects.toString(itemsRowsHtml, "");
  }

  public static OrderSummaryParams from(Map<String, ?> data) {
    return new OrderSummaryParams(
        EmailTemplateUtil.text(data, "order_status"),
        EmailTemplateUtil.text(data, "order_payment_status"),
        EmailTemplateUtil.text(data, "order_shipment_status"),
        EmailTemplateUtil.text(data, "order_total"),
        EmailTemplateUtil.text(data, "order_items_rows"));
  }

  public void putPlaceholders(Map<String, String> target) {
    target.put("order_status", orderStatus);
    target.put("order_payment_status", paymentStatus);
    target.put("order_shipment_status", shipmentStatus);
    target.put("order_total", total);
  }

  public void putRawPlaceholders(Map<String, String> target) {
    target.put("order_items_rows", itemsRowsHtml);
  }
}
