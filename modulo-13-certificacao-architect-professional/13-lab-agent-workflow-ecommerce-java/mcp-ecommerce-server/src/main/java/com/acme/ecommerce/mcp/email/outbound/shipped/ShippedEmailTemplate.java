package com.acme.ecommerce.mcp.email.outbound.shipped;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import java.util.List;

public final class ShippedEmailTemplate {

  public static final String ID = "shipment-shipped";
  public static final String SUBJECT = "Pedido {{order_number}} enviado - {{store_name}}";
  public static final String HTML = "html/outbound/shipped/shipment-shipped.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(ID, SUBJECT, HTML, List.of(), false);

  private ShippedEmailTemplate() {}
}
