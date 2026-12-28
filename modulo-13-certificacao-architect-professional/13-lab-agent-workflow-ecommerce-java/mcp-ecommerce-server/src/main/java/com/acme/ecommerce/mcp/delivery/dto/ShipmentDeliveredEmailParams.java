package com.acme.ecommerce.mcp.delivery.dto;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** DTO com os {{param}} do template SHIPMENT_DELIVERED. */
public final class ShipmentDeliveredEmailParams implements EmailTemplateParams {

  private final String carrierName;
  private final String customerEmail;
  private final String customerName;
  private final String deliveredAt;
  private final String orderNumber;
  private final String shipmentStatus;
  private final String storeName;
  private final String supportEmail;
  private final String trackingCode;
  private final String itemsHtml;

  public ShipmentDeliveredEmailParams(
      String carrierName,
      String customerEmail,
      String customerName,
      String deliveredAt,
      String orderNumber,
      String shipmentStatus,
      String storeName,
      String supportEmail,
      String trackingCode,
      String itemsHtml) {
    this.carrierName = Objects.toString(carrierName, "");
    this.customerEmail = Objects.toString(customerEmail, "");
    this.customerName = Objects.toString(customerName, "");
    this.deliveredAt = Objects.toString(deliveredAt, "");
    this.orderNumber = Objects.toString(orderNumber, "");
    this.shipmentStatus = Objects.toString(shipmentStatus, "");
    this.storeName = Objects.toString(storeName, "");
    this.supportEmail = Objects.toString(supportEmail, "");
    this.trackingCode = Objects.toString(trackingCode, "");
    this.itemsHtml = Objects.toString(itemsHtml, "");
  }

  @Override
  public Map<String, String> placeholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("carrier_name", carrierName);
    m.put("customer_email", customerEmail);
    m.put("customer_name", customerName);
    m.put("delivered_at", deliveredAt);
    m.put("order_number", orderNumber);
    m.put("shipment_status", shipmentStatus);
    m.put("store_name", storeName);
    m.put("support_email", supportEmail);
    m.put("tracking_code", trackingCode);
    return m;
  }

  @Override
  public Map<String, String> rawPlaceholders() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("items_html", itemsHtml);
    return m;
  }
}
