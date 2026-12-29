package com.acme.ecommerce.mcp.email.support.delivery;

import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentContext;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateEnrichmentStrategy;
import com.acme.ecommerce.mcp.email.support.shared.label.ShipmentStatusLabel;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTableEnricher;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTemplateVar;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class DeliverySupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  private final OrderSummaryTableEnricher orderSummary;

  public DeliverySupportTemplateEnrichment(OrderSummaryTableEnricher orderSummary) {
    this.orderSummary = orderSummary;
  }

  @Override
  public String templateId() {
    return EmailTemplateType.SUPPORT_DELIVERY.templateId();
  }

  @Override
  public Set<String> rawHtmlKeys() {
    return Set.of(OrderSummaryTemplateVar.ORDER_ITEMS_ROWS);
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    String rawShipment = context.order().shipment_status();
    TemplateVars vars = context.vars();
    vars.putIfBlank(DeliveryTemplateVar.SHIPMENT_STATUS, ShipmentStatusLabel.humanize(rawShipment));
    vars.putIfBlank(DeliveryTemplateVar.SLA_DAYS, String.valueOf(context.deliverySlaDays()));
    vars.putIfBlank(DeliveryTemplateVar.TRACKING_CODE, DeliveryCopy.TRACKING_UNAVAILABLE);
    vars.putIfBlank(
        DeliveryTemplateVar.ASSESSMENT,
        DeliveryAssessmentMessage.forShipment(rawShipment, context.deliverySlaDays()));
    orderSummary.apply(vars, context.order());
  }
}
