package com.acme.ecommerce.mcp.purchase.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template PURCHASE_CONFIRMATION. */
public final class PurchaseConfirmationEmailParams implements EmailTemplateParams {

  private final String customerEmail;
  private final String customerName;
  private final String orderDate;
  private final String orderNumber;
  private final String orderTotal;
  private final String paymentMethod;
  private final String paymentStatus;
  private final String storeName;
  private final String supportEmail;
  private final String itemsHtml;

  public PurchaseConfirmationEmailParams(
      String customerEmail,
      String customerName,
      String orderDate,
      String orderNumber,
      String orderTotal,
      String paymentMethod,
      String paymentStatus,
      String storeName,
      String supportEmail,
      String itemsHtml) {
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.orderDate = Objects.toString(orderDate, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.orderTotal = Objects.toString(orderTotal, "");
    this.paymentMethod = Objects.toString(paymentMethod, "");
    this.paymentStatus = Objects.toString(paymentStatus, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.itemsHtml = Objects.toString(itemsHtml, "");
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("order_date", orderDate);
    m.put("order_number", orderNumber);
    m.put("order_total", orderTotal);
    m.put("payment_method", paymentMethod);
    m.put("payment_status", paymentStatus);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    return m;
  }

  @Override
  public Map<String, String> rawPlaceholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("items_html", itemsHtml);
    return m;
  }
}
