package com.acme.ecommerce.mcp.payments.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.payments.dto.PaymentIdentifiedEmailParams;

/** Strategy do template PAYMENT_IDENTIFIED: assunto e DTO de parâmetros. */
public final class PaymentIdentifiedEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Pagamento do pedido {{order_number}} identificado - {{store_name}}";

  private final PaymentIdentifiedEmailParams params;

  public PaymentIdentifiedEmailStrategy(PaymentIdentifiedEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.PAYMENT_IDENTIFIED;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public PaymentIdentifiedEmailParams getParams() {
    return params;
  }
}
