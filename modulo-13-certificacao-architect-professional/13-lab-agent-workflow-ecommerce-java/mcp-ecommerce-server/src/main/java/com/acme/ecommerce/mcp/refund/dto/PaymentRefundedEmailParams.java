package com.acme.ecommerce.mcp.refund.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template PAYMENT_REFUNDED. */
public final class PaymentRefundedEmailParams implements EmailTemplateParams {

  private final String customerEmail;
  private final String customerName;
  private final String orderNumber;
  private final String paymentMethod;
  private final String paymentStatus;
  private final String refundAmount;
  private final String refundScopeLabel;
  private final String refundScope;
  private final String refundedAt;
  private final String storeName;
  private final String supportEmail;
  private final String transactionId;
  private final String transactionRef;
  private final String itemsHtml;

  public PaymentRefundedEmailParams(
      String customerEmail,
      String customerName,
      String orderNumber,
      String paymentMethod,
      String paymentStatus,
      String refundAmount,
      String refundScopeLabel,
      String refundScope,
      String refundedAt,
      String storeName,
      String supportEmail,
      String transactionId,
      String transactionRef,
      String itemsHtml) {
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.paymentMethod = Objects.toString(paymentMethod, "");
    this.paymentStatus = Objects.toString(paymentStatus, "");
    this.refundAmount = Objects.toString(refundAmount, "");
    this.refundScopeLabel = Objects.toString(refundScopeLabel, "");
    this.refundScope = Objects.toString(refundScope, "");
    this.refundedAt = Objects.toString(refundedAt, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.transactionId = Objects.toString(transactionId, "");
    this.transactionRef = Objects.toString(transactionRef, "");
    this.itemsHtml = Objects.toString(itemsHtml, "");
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("order_number", orderNumber);
    m.put("payment_method", paymentMethod);
    m.put("payment_status", paymentStatus);
    m.put("refund_amount", refundAmount);
    m.put("refund_scope_label", refundScopeLabel);
    m.put("refund_scope", refundScope);
    m.put("refunded_at", refundedAt);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    m.put("transaction_id", transactionId);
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
