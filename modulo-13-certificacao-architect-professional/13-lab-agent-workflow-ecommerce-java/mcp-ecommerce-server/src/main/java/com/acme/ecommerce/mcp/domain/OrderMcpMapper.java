package com.acme.ecommerce.mcp.domain;

import com.acme.ecommerce.mcp.persistence.entity.CustomerEntity;
import com.acme.ecommerce.mcp.persistence.entity.OrderItemEntity;
import com.acme.ecommerce.mcp.persistence.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.persistence.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import com.acme.ecommerce.mcp.support.PiiUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OrderMcpMapper {

  public Map<String, Object> toCustomerLookup(CustomerEntity customer) {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("customer_id", String.valueOf(customer.getId()));
    out.put("status", customer.getStatus() == 1 ? "active" : "inactive");
    out.put("group_id", customer.getGroupId());
    out.put("email", PiiUtils.maskEmail(customer.getEmail()));
    out.put("created_at", customer.getCreatedAt());
    return out;
  }

  public Map<String, Object> toOrderDto(
      SalesOrderEntity order,
      List<OrderItemEntity> items,
      List<PaymentTransactionEntity> transactions) {
    Map<String, Object> dto = new LinkedHashMap<>();
    dto.put("id", String.valueOf(order.getId()));
    dto.put("order_id", order.getOrderNumber());
    dto.put("order_number", order.getOrderNumber());
    dto.put("uuid", order.getUuid().toString());
    dto.put(
        "customer_id",
        order.getCustomerId() != null ? String.valueOf(order.getCustomerId()) : null);
    dto.put("customer_email", order.getCustomerEmail());
    dto.put("customer_full_name", order.getCustomerFullName());
    dto.put("status", order.getStatus());
    dto.put("payment_status", order.getPaymentStatus());
    dto.put("shipment_status", order.getShipmentStatus());
    dto.put("currency", order.getCurrency());
    dto.put("grand_total", order.getGrandTotal());
    dto.put("total_cents", MoneyUtils.toCents(order.getGrandTotal()));
    dto.put("payment_method", order.getPaymentMethod());
    dto.put("payment_method_name", order.getPaymentMethodName());
    dto.put("items", items.stream().map(this::toItemMap).toList());
    dto.put("transactions", transactions.stream().map(this::toTxMap).toList());
    dto.put("created_at", order.getCreatedAt());
    dto.put("placed_at", order.getPlacedAt());
    return dto;
  }

  private Map<String, Object> toItemMap(OrderItemEntity item) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("sku", item.getProductSku());
    row.put("name", item.getProductName());
    row.put("qty", item.getQty());
    row.put(
        "unit_cents",
        MoneyUtils.toCents(item.getFinalPrice() != null ? item.getFinalPrice() : item.getProductPrice()));
    row.put(
        "line_total_cents",
        MoneyUtils.toCents(
            item.getLineTotalInclTax() != null ? item.getLineTotalInclTax() : item.getLineTotal()));
    row.put("variant_options", item.getVariantOptions());
    return row;
  }

  public Map<String, Object> toTxMap(PaymentTransactionEntity tx) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", tx.getUuid().toString());
    row.put("transaction_id", tx.getTransactionId());
    row.put("type", tx.getTransactionType());
    row.put("action", tx.getPaymentAction());
    row.put("amount_cents", MoneyUtils.toCents(tx.getAmount()));
    row.put("created_at", tx.getCreatedAt());
    return row;
  }
}