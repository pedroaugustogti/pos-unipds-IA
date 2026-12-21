package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.email.support.enrich.label.DeliveryAssessmentMessage;
import com.acme.ecommerce.mcp.email.support.enrich.label.ShipmentStatusLabel;
import org.springframework.stereotype.Component;

@Component
public class DeliverySupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  @Override
  public SupportEmailTemplate template() {
    return SupportEmailTemplate.DELIVERY;
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    String rawShipment = SupportText.text(context.order().get("shipment_status"));
    var vars = context.vars();
    TemplateVarsMutator.putIfBlank(vars, "shipment_status", ShipmentStatusLabel.humanize(rawShipment));
    TemplateVarsMutator.putIfBlank(vars, "sla_days", String.valueOf(context.deliverySlaDays()));
    TemplateVarsMutator.putIfBlank(vars, "tracking_code", "Ainda não disponível");
    TemplateVarsMutator.putIfBlank(
        vars,
        "assessment",
        DeliveryAssessmentMessage.forShipment(rawShipment, context.deliverySlaDays()));
    OrderSummaryTableEnricher.apply(vars, context.order());
  }
}