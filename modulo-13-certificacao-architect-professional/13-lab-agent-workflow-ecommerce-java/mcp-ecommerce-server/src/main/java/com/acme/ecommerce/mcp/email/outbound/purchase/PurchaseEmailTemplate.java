package com.acme.ecommerce.mcp.email.outbound.purchase;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import java.util.List;

public final class PurchaseEmailTemplate {

  public static final String ID = "purchase-confirmation";
  public static final String SUBJECT = "Pedido {{order_number}} confirmado - {{store_name}}";
  public static final String HTML = "html/outbound/purchase/purchase-confirmation.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(ID, SUBJECT, HTML, List.of(), false);

  private PurchaseEmailTemplate() {}
}
