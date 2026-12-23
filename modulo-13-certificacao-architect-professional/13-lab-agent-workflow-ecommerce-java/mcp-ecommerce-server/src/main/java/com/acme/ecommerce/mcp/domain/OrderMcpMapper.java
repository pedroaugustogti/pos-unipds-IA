package com.acme.ecommerce.mcp.domain;

import com.acme.ecommerce.mcp.domain.OrderToolViews.CustomerLookup;
import com.acme.ecommerce.mcp.domain.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.domain.OrderToolViews.OrderLineItem;
import com.acme.ecommerce.mcp.domain.OrderToolViews.PaymentTransaction;
import com.acme.ecommerce.mcp.persistence.evershop.entity.CustomerEntity;
import com.acme.ecommerce.mcp.persistence.evershop.entity.OrderItemEntity;
import com.acme.ecommerce.mcp.persistence.evershop.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.persistence.evershop.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import com.acme.ecommerce.mcp.support.PiiUtils;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OrderMcpMapper {

  public Map<String, Object> toCustomerLookup(CustomerEntity customer) {
    return new CustomerLookup(
            String.valueOf(customer.getId()),
            customer.getStatus() == 1 ? "active" : "inactive",
            customer.getGroupId(),
            PiiUtils.maskEmail(customer.getEmail()),
            customer.getCreatedAt())
        .toToolMap();
  }

  public Map<String, Object> toOrderDto(
      SalesOrderEntity order,
      List<OrderItemEntity> items,
      List<PaymentTransactionEntity> transactions) {
    return toOrderDetail(order, items, transactions).toToolMap();
  }

  public OrderDetail toOrderDetail(
      SalesOrderEntity order,
      List<OrderItemEntity> items,
      List<PaymentTransactionEntity> transactions) {
    return new OrderDetail(
        String.valueOf(order.getId()),
        order.getOrderNumber(),
        order.getOrderNumber(),
        order.getUuid().toString(),
        order.getCustomerId() != null ? String.valueOf(order.getCustomerId()) : null,
        order.getCustomerEmail(),
        order.getCustomerFullName(),
        order.getStatus(),
        order.getPaymentStatus(),
        order.getShipmentStatus(),
        order.getCurrency(),
        order.getGrandTotal(),
        MoneyUtils.toCents(order.getGrandTotal()),
        order.getPaymentMethod(),
        order.getPaymentMethodName(),
        items.stream().map(this::toLineItem).toList(),
        transactions.stream().map(this::toPaymentTx).toList(),
        order.getCreatedAt(),
        order.getPlacedAt());
  }

  private OrderLineItem toLineItem(OrderItemEntity item) {
    return new OrderLineItem(
        item.getProductSku(),
        item.getProductName(),
        item.getQty(),
        MoneyUtils.toCents(
            item.getFinalPrice() != null ? item.getFinalPrice() : item.getProductPrice()),
        MoneyUtils.toCents(
            item.getLineTotalInclTax() != null ? item.getLineTotalInclTax() : item.getLineTotal()),
        item.getVariantOptions());
  }

  public Map<String, Object> toTxMap(PaymentTransactionEntity tx) {
    return toPaymentTx(tx).toToolMap();
  }

  private PaymentTransaction toPaymentTx(PaymentTransactionEntity tx) {
    return new PaymentTransaction(
        tx.getUuid().toString(),
        tx.getTransactionId(),
        tx.getTransactionType(),
        tx.getPaymentAction(),
        MoneyUtils.toCents(tx.getAmount()),
        tx.getCreatedAt());
  }
}