package com.acme.ecommerce.mcp.delivery.email;

import com.acme.ecommerce.mcp.delivery.dto.ShipmentDeliveredEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;

/** Strategy do template SHIPMENT_DELIVERED: assunto e DTO de parâmetros. */
public final class ShipmentDeliveredEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Pedido {{order_number}} entregue - {{store_name}}";

  private final ShipmentDeliveredEmailParams params;

  public ShipmentDeliveredEmailStrategy(ShipmentDeliveredEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SHIPMENT_DELIVERED;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public ShipmentDeliveredEmailParams getParams() {
    return params;
  }
}
