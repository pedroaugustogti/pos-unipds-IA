package com.acme.ecommerce.mcp.email.outbound.identified;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import java.util.List;

public final class IdentifiedEmailTemplate {

  public static final String ID = "payment-identified";
  public static final String SUBJECT =
      "Pagamento do pedido {{order_number}} identificado - {{store_name}}";
  public static final String HTML = "html/outbound/identified/payment-identified.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(ID, SUBJECT, HTML, List.of(), false);

  private IdentifiedEmailTemplate() {}
}
