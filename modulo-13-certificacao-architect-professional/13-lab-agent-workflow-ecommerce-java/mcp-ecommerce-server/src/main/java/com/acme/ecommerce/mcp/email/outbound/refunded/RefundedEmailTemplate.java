package com.acme.ecommerce.mcp.email.outbound.refunded;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import java.util.List;

public final class RefundedEmailTemplate {

  public static final String ID = "payment-refunded";
  public static final String SUBJECT =
      "Reembolso do pedido {{order_number}} realizado - {{store_name}}";
  public static final String HTML = "html/outbound/refunded/payment-refunded.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(ID, SUBJECT, HTML, List.of(), false);

  private RefundedEmailTemplate() {}
}
