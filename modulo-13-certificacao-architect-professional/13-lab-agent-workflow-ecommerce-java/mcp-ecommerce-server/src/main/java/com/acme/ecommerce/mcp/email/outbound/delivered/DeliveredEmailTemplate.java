package com.acme.ecommerce.mcp.email.outbound.delivered;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import java.util.List;

public final class DeliveredEmailTemplate {

  public static final String ID = "shipment-delivered";
  public static final String SUBJECT = "Pedido {{order_number}} entregue - {{store_name}}";
  public static final String HTML = "html/outbound/delivered/shipment-delivered.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(ID, SUBJECT, HTML, List.of(), false);

  private DeliveredEmailTemplate() {}
}
