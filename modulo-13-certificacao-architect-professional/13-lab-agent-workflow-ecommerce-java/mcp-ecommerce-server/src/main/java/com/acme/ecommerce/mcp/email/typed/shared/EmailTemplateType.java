package com.acme.ecommerce.mcp.email.typed.shared;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Todos os tipos de template de e-mail. {@code templateId} é o contrato usado pelo MCP
 * (send_email) e pelo hook de política; {@code relativePath} é relativo a {@code templates/email/}.
 */
public enum EmailTemplateType {

  PURCHASE_CONFIRMATION("purchase-confirmation", "html/outbound/purchase/purchase-confirmation.html", false),
  SHIPMENT_SHIPPED("shipment-shipped", "html/outbound/shipped/shipment-shipped.html", false),
  SHIPMENT_DELIVERED("shipment-delivered", "html/outbound/delivered/shipment-delivered.html", false),
  SHIPMENT_CANCELED("shipment-canceled", "html/outbound/canceled/shipment-canceled.html", false),
  PAYMENT_IDENTIFIED("payment-identified", "html/outbound/identified/payment-identified.html", false),
  PAYMENT_REFUNDED("payment-refunded", "html/outbound/refunded/payment-refunded.html", false),
  SUPPORT_REFUND("support-refund", "html/support/refund/support-refund.html", true),
  SUPPORT_DELIVERY("support-delivery", "html/support/delivery/support-delivery.html", true),
  SUPPORT_PAYMENT("support-payment", "html/support/payment/support-payment.html", true),
  SUPPORT_MISSING_ORDER("support-missing-order", "html/support/missing-order/support-missing-order.html", true),
  SUPPORT_MISSING_REASON("support-missing-reason", "html/support/missing-reason/support-missing-reason.html", true);

  private final String templateId;
  private final String relativePath;
  private final boolean supportReply;

  EmailTemplateType(String templateId, String relativePath, boolean supportReply) {
    this.templateId = templateId;
    this.relativePath = relativePath;
    this.supportReply = supportReply;
  }

  public String templateId() {
    return templateId;
  }

  public String relativePath() {
    return relativePath;
  }

  /** Templates de resposta de suporte exigem email_id e correlacionam o reply. */
  public boolean supportReply() {
    return supportReply;
  }

  public static Optional<EmailTemplateType> fromTemplateId(String templateId) {
    if (templateId == null) {
      return Optional.empty();
    }
    String id = templateId.trim();
    return Arrays.stream(values()).filter(t -> t.templateId.equals(id)).findFirst();
  }

  public static Set<String> supportReplyIds() {
    return Arrays.stream(values())
        .filter(EmailTemplateType::supportReply)
        .map(t -> t.templateId)
        .collect(Collectors.toUnmodifiableSet());
  }
}
