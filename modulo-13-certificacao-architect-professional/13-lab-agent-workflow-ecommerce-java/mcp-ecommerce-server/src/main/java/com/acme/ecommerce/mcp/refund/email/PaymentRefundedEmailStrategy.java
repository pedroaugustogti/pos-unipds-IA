package com.acme.ecommerce.mcp.refund.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.refund.dto.PaymentRefundedEmailParams;

/** Strategy do template PAYMENT_REFUNDED: assunto e DTO de parâmetros. */
public final class PaymentRefundedEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Reembolso do pedido {{order_number}} realizado - {{store_name}}";

  private final PaymentRefundedEmailParams params;

  public PaymentRefundedEmailStrategy(PaymentRefundedEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.PAYMENT_REFUNDED;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public PaymentRefundedEmailParams getParams() {
    return params;
  }
}
