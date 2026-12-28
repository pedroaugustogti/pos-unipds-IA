package com.acme.ecommerce.mcp.delivery.email;

import com.acme.ecommerce.mcp.delivery.dto.SupportDeliveryEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;

/** Strategy do template SUPPORT_DELIVERY: assunto e DTO de parâmetros. */
public final class SupportDeliveryEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Entrega pedido {{order_number}}";

  private final SupportDeliveryEmailParams params;

  public SupportDeliveryEmailStrategy(SupportDeliveryEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_DELIVERY;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public SupportDeliveryEmailParams getParams() {
    return params;
  }
}
