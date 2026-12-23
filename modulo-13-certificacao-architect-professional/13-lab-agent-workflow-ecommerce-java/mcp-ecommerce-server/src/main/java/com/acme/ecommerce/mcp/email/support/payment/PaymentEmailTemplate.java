package com.acme.ecommerce.mcp.email.support.payment;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import java.util.List;

public final class PaymentEmailTemplate {

  public static final String ID = "support-payment";
  public static final String SUBJECT = "Pagamento pedido {{order_number}}";
  public static final String HTML = "html/support/payment/support-payment.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(
          ID,
          SUBJECT,
          HTML,
          List.of(
              PaymentTemplateVar.PAYMENT_STATUS,
              PaymentTemplateVar.PAYMENT_AMOUNT,
              TemplateVar.CASE_ID.key(),
              TemplateVar.ORDER_NUMBER.key()),
          true);

  private PaymentEmailTemplate() {}
}
