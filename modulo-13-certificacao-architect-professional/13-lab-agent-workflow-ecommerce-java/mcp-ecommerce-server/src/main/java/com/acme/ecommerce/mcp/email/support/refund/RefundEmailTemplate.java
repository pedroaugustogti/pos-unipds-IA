package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import java.util.List;

public final class RefundEmailTemplate {

  public static final String ID = "support-refund";
  public static final String SUBJECT = "Reembolso pedido {{order_number}}";
  public static final String HTML = "html/support/refund/support-refund.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(
          ID,
          SUBJECT,
          HTML,
          List.of(
              RefundTemplateVar.REFUND_STATUS,
              RefundTemplateVar.REFUND_AMOUNT,
              RefundTemplateVar.REFUND_REASON,
              TemplateVar.CASE_ID.key(),
              TemplateVar.ORDER_NUMBER.key()),
          true);

  private RefundEmailTemplate() {}
}
