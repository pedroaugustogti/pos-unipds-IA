package com.acme.ecommerce.mcp.email.support.delivery;

import com.acme.ecommerce.mcp.email.common.template.EmailTemplateSpec;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import java.util.List;

public final class DeliveryEmailTemplate {

  public static final String ID = "support-delivery";
  public static final String SUBJECT = "Entrega pedido {{order_number}}";
  public static final String HTML = "html/support/delivery/support-delivery.html";

  public static final EmailTemplateSpec SPEC =
      new EmailTemplateSpec(
          ID,
          SUBJECT,
          HTML,
          List.of(TemplateVar.CASE_ID.key(), TemplateVar.ORDER_NUMBER.key()),
          true);

  private DeliveryEmailTemplate() {}
}
