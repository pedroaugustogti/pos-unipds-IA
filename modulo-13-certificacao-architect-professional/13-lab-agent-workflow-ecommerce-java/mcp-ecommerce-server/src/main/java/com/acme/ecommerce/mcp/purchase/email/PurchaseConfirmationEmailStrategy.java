package com.acme.ecommerce.mcp.purchase.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.purchase.dto.PurchaseConfirmationEmailParams;

/** Strategy do template PURCHASE_CONFIRMATION: assunto e DTO de parâmetros. */
public final class PurchaseConfirmationEmailStrategy implements EmailTemplateStrategy {

  static final String SUBJECT = "Pedido {{order_number}} confirmado - {{store_name}}";

  private final PurchaseConfirmationEmailParams params;

  public PurchaseConfirmationEmailStrategy(PurchaseConfirmationEmailParams params) {
    this.params = params;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.PURCHASE_CONFIRMATION;
  }

  @Override
  public String subjectTemplate() {
    return SUBJECT;
  }

  @Override
  public PurchaseConfirmationEmailParams getParams() {
    return params;
  }
}
