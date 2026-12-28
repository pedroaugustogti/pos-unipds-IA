package com.acme.ecommerce.mcp.email.support.shared;

import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;

/** Pedido resolvido + vars mutáveis para um template de suporte. */
public record SupportEnrichmentContext(
    String templateId,
    TemplateVars vars,
    OrderDetail order,
    String orderRef,
    String recipientEmail,
    int deliverySlaDays) {

  public String currency() {
    return order.currency();
  }

  public String claimantEmail() {
    return recipientEmail == null ? "" : recipientEmail.trim();
  }
}
