package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.domain.EvershopOrderService;
import java.util.Map;

/** Pedido resolvido + vars mutáveis para um template de suporte. */
public record SupportEnrichmentContext(
    SupportEmailTemplate template,
    Map<String, Object> vars,
    Map<String, Object> order,
    String orderRef,
    String recipientEmail,
    EvershopOrderService orders,
    int deliverySlaDays) {

  String currency() {
    return String.valueOf(order.get("currency"));
  }

  String claimantEmail() {
    return recipientEmail == null ? "" : recipientEmail.trim();
  }
}