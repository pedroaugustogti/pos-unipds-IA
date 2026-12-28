package com.acme.ecommerce.mcp.payments.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template SUPPORT_PAYMENT. */
public final class SupportPaymentEmailParams implements EmailTemplateParams {

  private final String caseId;
  private final String customerEmail;
  private final String customerName;
  private final String orderNumber;
  private final String paymentAmount;
  private final String paymentMethod;
  private final String paymentStatus;
  private final String paymentTransactionId;
  private final String storeName;
  private final String supportEmail;
  private final String supportMessage;

  public SupportPaymentEmailParams(
      String caseId,
      String customerEmail,
      String customerName,
      String orderNumber,
      String paymentAmount,
      String paymentMethod,
      String paymentStatus,
      String paymentTransactionId,
      String storeName,
      String supportEmail,
      String supportMessage) {
    this.caseId = Objects.toString(caseId, "");
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.paymentAmount = Objects.toString(paymentAmount, "");
    this.paymentMethod = Objects.toString(paymentMethod, "");
    this.paymentStatus = Objects.toString(paymentStatus, "");
    this.paymentTransactionId = Objects.toString(paymentTransactionId, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.supportMessage = Objects.toString(supportMessage, "");
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("case_id", caseId);
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("order_number", orderNumber);
    m.put("payment_amount", paymentAmount);
    m.put("payment_method", paymentMethod);
    m.put("payment_status", paymentStatus);
    m.put("payment_transaction_id", paymentTransactionId);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    m.put("support_message", supportMessage);
    return m;
  }

  @Override
  public Map<String, String> rawPlaceholders() {
    Map<String, String> m = new LinkedHashMap<>();
    // sem blocos HTML sem escape
    return m;
  }
}
