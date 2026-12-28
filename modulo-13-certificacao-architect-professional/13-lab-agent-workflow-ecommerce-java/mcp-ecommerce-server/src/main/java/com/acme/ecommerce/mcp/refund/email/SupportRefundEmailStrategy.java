package com.acme.ecommerce.mcp.refund.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.refund.dto.SupportRefundEmailParams;

/** Strategy do template SUPPORT_REFUND: assunto e DTO de parâmetros. */
public final class SupportRefundEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Reembolso pedido {{order_number}}";

  private final SupportRefundEmailParams params;

  public SupportRefundEmailStrategy(SupportRefundEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_REFUND;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public SupportRefundEmailParams getParams() {
    return params;
  }
}
