package com.acme.ecommerce.mcp.cancel.email;

import com.acme.ecommerce.mcp.cancel.dto.ShipmentCanceledEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;

/** Strategy do template SHIPMENT_CANCELED: assunto e DTO de parâmetros. */
public final class ShipmentCanceledEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Envio do pedido {{order_number}} cancelado - {{store_name}}";

  private final ShipmentCanceledEmailParams params;

  public ShipmentCanceledEmailStrategy(ShipmentCanceledEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SHIPMENT_CANCELED;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public ShipmentCanceledEmailParams getParams() {
    return params;
  }
}
