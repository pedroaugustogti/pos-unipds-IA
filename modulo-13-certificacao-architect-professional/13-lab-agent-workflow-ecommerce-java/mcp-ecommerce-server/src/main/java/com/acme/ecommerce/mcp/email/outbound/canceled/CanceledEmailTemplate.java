package com.acme.ecommerce.mcp.email.outbound.canceled;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import java.util.List;

public final class CanceledEmailTemplate {

  public static final String ID = "shipment-canceled";
  public static final String SUBJECT = "Envio do pedido {{order_number}} cancelado - {{store_name}}";
  public static final String HTML = "html/outbound/canceled/shipment-canceled.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(ID, SUBJECT, HTML, List.of(), false);

  private CanceledEmailTemplate() {}
}
