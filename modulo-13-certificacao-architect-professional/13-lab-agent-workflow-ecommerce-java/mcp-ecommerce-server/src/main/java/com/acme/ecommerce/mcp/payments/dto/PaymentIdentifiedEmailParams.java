package com.acme.ecommerce.mcp.payments.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template PAYMENT_IDENTIFIED. */
public final class PaymentIdentifiedEmailParams implements EmailTemplateParams {

  private final String customerEmail;
  private final String customerName;
  private final String orderNumber;
  private final String orderTotal;
  private final String paidAt;
  private final String paymentMethod;
  private final String paymentStatus;
  private final String storeName;
  private final String supportEmail;
  private final String transactionRef;
  private final String itemsHtml;

  public PaymentIdentifiedEmailParams(
      String customerEmail,
      String customerName,
      String orderNumber,
      String orderTotal,
      String paidAt,
      String paymentMethod,
      String paymentStatus,
      String storeName,
      String supportEmail,
      String transactionRef,
      String itemsHtml) {
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.orderTotal = Objects.toString(orderTotal, "");
    this.paidAt = Objects.toString(paidAt, "");
    this.paymentMethod = Objects.toString(paymentMethod, "");
    this.paymentStatus = Objects.toString(paymentStatus, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.transactionRef = Objects.toString(transactionRef, "");
    this.itemsHtml = Objects.toString(itemsHtml, "");
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("order_number", orderNumber);
    m.put("order_total", orderTotal);
    m.put("paid_at", paidAt);
    m.put("payment_method", paymentMethod);
    m.put("payment_status", paymentStatus);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    m.put("transaction_ref", transactionRef);
    return m;
  }

  @Override
  public Map<String, String> rawPlaceholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("items_html", itemsHtml);
    return m;
  }
}
