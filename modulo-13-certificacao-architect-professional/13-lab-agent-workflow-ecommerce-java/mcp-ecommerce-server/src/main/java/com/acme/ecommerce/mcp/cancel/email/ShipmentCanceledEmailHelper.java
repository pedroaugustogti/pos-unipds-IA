package com.acme.ecommerce.mcp.cancel.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.cancel.dto.ShipmentCanceledEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template SHIPMENT_CANCELED: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class ShipmentCanceledEmailHelper {

  public ShipmentCanceledEmailParams populate(Map<String, ?> data) {
    return new ShipmentCanceledEmailParams(
        EmailTemplateUtil.text(data, "canceled_at"),
        EmailTemplateUtil.text(data, "carrier_name"),
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "shipment_status"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "tracking_code"),
        EmailTemplateUtil.text(data, "items_html"));
  }

  public ShipmentCanceledEmailStrategy strategy(ShipmentCanceledEmailParams params) {
    return new ShipmentCanceledEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.SHIPMENT_CANCELED);
    return EmailTemplateUtil.render(template, params, true);
  }
}
