package com.acme.ecommerce.mcp.delivery.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template SUPPORT_DELIVERY. */
public final class SupportDeliveryEmailParams implements EmailTemplateParams {

  private final String assessment;
  private final String caseId;
  private final String customerEmail;
  private final String customerName;
  private final String orderNumber;
  private final String orderPaymentStatus;
  private final String orderStatus;
  private final String orderTotal;
  private final String shipmentStatus;
  private final String slaDays;
  private final String storeName;
  private final String supportEmail;
  private final String trackingCode;
  private final String orderItemsRows;

  public SupportDeliveryEmailParams(
      String assessment,
      String caseId,
      String customerEmail,
      String customerName,
      String orderNumber,
      String orderPaymentStatus,
      String orderStatus,
      String orderTotal,
      String shipmentStatus,
      String slaDays,
      String storeName,
      String supportEmail,
      String trackingCode,
      String orderItemsRows) {
    this.assessment = Objects.toString(assessment, "");
    this.caseId = Objects.toString(caseId, "");
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.orderPaymentStatus = Objects.toString(orderPaymentStatus, "");
    this.orderStatus = Objects.toString(orderStatus, "");
    this.orderTotal = Objects.toString(orderTotal, "");
    this.shipmentStatus = Objects.toString(shipmentStatus, "");
    this.slaDays = Objects.toString(slaDays, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.trackingCode = Objects.toString(trackingCode, "");
    this.orderItemsRows = Objects.toString(orderItemsRows, "");
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("assessment", assessment);
    m.put("case_id", caseId);
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("order_number", orderNumber);
    m.put("order_payment_status", orderPaymentStatus);
    m.put("order_status", orderStatus);
    m.put("order_total", orderTotal);
    m.put("shipment_status", shipmentStatus);
    m.put("sla_days", slaDays);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    m.put("tracking_code", trackingCode);
    return m;
  }

  @Override
  public Map<String, String> rawPlaceholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("order_items_rows", orderItemsRows);
    return m;
  }
}
