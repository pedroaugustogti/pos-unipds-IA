package com.acme.ecommerce.mcp.payments.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.payments.dto.SupportPaymentEmailParams;

/** Strategy do template SUPPORT_PAYMENT: assunto e DTO de parâmetros. */
public final class SupportPaymentEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Pagamento pedido {{order_number}}";

  private final SupportPaymentEmailParams params;

  public SupportPaymentEmailStrategy(SupportPaymentEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_PAYMENT;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public SupportPaymentEmailParams getParams() {
    return params;
  }
}
