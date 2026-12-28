package com.acme.ecommerce.mcp.shipped.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.shipped.dto.ShipmentShippedEmailParams;

/** Strategy do template SHIPMENT_SHIPPED: assunto e DTO de parâmetros. */
public final class ShipmentShippedEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Pedido {{order_number}} enviado - {{store_name}}";

  private final ShipmentShippedEmailParams params;

  public ShipmentShippedEmailStrategy(ShipmentShippedEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SHIPMENT_SHIPPED;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public ShipmentShippedEmailParams getParams() {
    return params;
  }
}
