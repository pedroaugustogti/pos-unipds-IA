package com.acme.ecommerce.mcp.refund.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.OrderSummaryParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template SUPPORT_REFUND. */
public final class SupportRefundEmailParams implements EmailTemplateParams {

  private final String caseId;
  private final String customerEmail;
  private final String customerName;
  private final String orderNumber;
  private final String refundAmount;
  private final String refundReason;
  private final String refundStatus;
  private final String storeName;
  private final String supportEmail;
  private final String supportMessage;
  private final OrderSummaryParams orderSummary;
  private final RefundGuidanceParams guidance;

  public SupportRefundEmailParams(
      String caseId,
      String customerEmail,
      String customerName,
      String orderNumber,
      String refundAmount,
      String refundReason,
      String refundStatus,
      String storeName,
      String supportEmail,
      String supportMessage,
      OrderSummaryParams orderSummary,
      RefundGuidanceParams guidance) {
    this.caseId = Objects.toString(caseId, "");
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.refundAmount = Objects.toString(refundAmount, "");
    this.refundReason = Objects.toString(refundReason, "");
    this.refundStatus = Objects.toString(refundStatus, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.supportMessage = Objects.toString(supportMessage, "");
    this.orderSummary =
        orderSummary != null ? orderSummary : new OrderSummaryParams(null, null, null, null, null);
    this.guidance = guidance != null ? guidance : new RefundGuidanceParams(null, null);
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("case_id", caseId);
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("order_number", orderNumber);
    m.put("refund_amount", refundAmount);
    m.put("refund_reason", refundReason);
    m.put("refund_status", refundStatus);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    m.put("support_message", supportMessage);
    orderSummary.putPlaceholders(m);
    return m;
  }

  @Override
  public Map<String, String> rawPlaceholders() {
    Map<String, String> m = new LinkedHashMap<>();
    orderSummary.putRawPlaceholders(m);
    guidance.putRawPlaceholders(m);
    return m;
  }
}
