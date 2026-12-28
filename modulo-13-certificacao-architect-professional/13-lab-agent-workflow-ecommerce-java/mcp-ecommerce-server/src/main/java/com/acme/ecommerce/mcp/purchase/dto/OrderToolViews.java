package com.acme.ecommerce.mcp.purchase.dto;

import com.acme.ecommerce.mcp.purchase.service.OrderMcpMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** DTOs MCP para lookup de pedido — {@link OrderMcpMapper}. */
public final class OrderToolViews {

  private OrderToolViews() {}

  public record CustomerLookup(
      String customer_id, String status, Integer group_id, String email, Object created_at) {

    public Map<String, Object> toToolMap() {
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("customer_id", customer_id);
      out.put("status", status);
      out.put("group_id", group_id);
      out.put("email", email);
      out.put("created_at", created_at);
      return out;
    }
  }

  public record OrderLineItem(
      String sku,
      String name,
      Integer qty,
      long unit_cents,
      long line_total_cents,
      Object variant_options) {

    public Map<String, Object> toToolMap() {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("sku", sku);
      row.put("name", name);
      row.put("qty", qty);
      row.put("unit_cents", unit_cents);
      row.put("line_total_cents", line_total_cents);
      row.put("variant_options", variant_options);
      return row;
    }
  }

  public record PaymentTransaction(
      String id,
      String transaction_id,
      String type,
      String action,
      long amount_cents,
      Object created_at) {

    public Map<String, Object> toToolMap() {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", id);
      row.put("transaction_id", transaction_id);
      row.put("type", type);
      row.put("action", action);
      row.put("amount_cents", amount_cents);
      row.put("created_at", created_at);
      return row;
    }
  }

  public record OrderDetail(
      String id,
      String order_id,
      String order_number,
      String uuid,
      String customer_id,
      String customer_email,
      String customer_full_name,
      String status,
      String payment_status,
      String shipment_status,
      String currency,
      Object grand_total,
      long total_cents,
      String payment_method,
      String payment_method_name,
      List<OrderLineItem> items,
      List<PaymentTransaction> transactions,
      Object created_at,
      Object placed_at) {

    public Map<String, Object> toToolMap() {
      Map<String, Object> dto = new LinkedHashMap<>();
      dto.put("id", id);
      dto.put("order_id", order_id);
      dto.put("order_number", order_number);
      dto.put("uuid", uuid);
      dto.put("customer_id", customer_id);
      dto.put("customer_email", customer_email);
      dto.put("customer_full_name", customer_full_name);
      dto.put("status", status);
      dto.put("payment_status", payment_status);
      dto.put("shipment_status", shipment_status);
      dto.put("currency", currency);
      dto.put("grand_total", grand_total);
      dto.put("total_cents", total_cents);
      dto.put("payment_method", payment_method);
      dto.put("payment_method_name", payment_method_name);
      dto.put("items", items.stream().map(OrderLineItem::toToolMap).toList());
      dto.put(
          "transactions", transactions.stream().map(PaymentTransaction::toToolMap).toList());
      dto.put("created_at", created_at);
      dto.put("placed_at", placed_at);
      return dto;
    }
  }

  public record PaymentVerification(
      String id,
      String order_id,
      String order_uuid,
      String status,
      long amount_cents,
      String currency,
      String method,
      String method_name,
      String payment_status_raw,
      String transaction_id,
      List<PaymentTransaction> transactions) {

    public Map<String, Object> toToolMap() {
      Map<String, Object> payment = new LinkedHashMap<>();
      payment.put("id", id);
      payment.put("order_id", order_id);
      payment.put("order_uuid", order_uuid);
      payment.put("status", status);
      payment.put("amount_cents", amount_cents);
      payment.put("currency", currency);
      payment.put("method", method);
      payment.put("method_name", method_name);
      payment.put("payment_status_raw", payment_status_raw);
      payment.put("transaction_id", transaction_id);
      payment.put(
          "transactions",
          transactions == null
              ? List.of()
              : transactions.stream().map(PaymentTransaction::toToolMap).toList());
      return payment;
    }
  }
}