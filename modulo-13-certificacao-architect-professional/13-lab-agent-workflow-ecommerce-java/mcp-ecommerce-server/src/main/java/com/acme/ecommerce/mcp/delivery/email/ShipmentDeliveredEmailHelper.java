package com.acme.ecommerce.mcp.delivery.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.delivery.dto.ShipmentDeliveredEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template SHIPMENT_DELIVERED: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class ShipmentDeliveredEmailHelper {

  public ShipmentDeliveredEmailParams populate(Map<String, ?> data) {
    return new ShipmentDeliveredEmailParams(
        EmailTemplateUtil.text(data, "carrier_name"),
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "delivered_at"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "shipment_status"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "tracking_code"),
        EmailTemplateUtil.text(data, "items_html"));
  }

  public ShipmentDeliveredEmailStrategy strategy(ShipmentDeliveredEmailParams params) {
    return new ShipmentDeliveredEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.SHIPMENT_DELIVERED);
    return EmailTemplateUtil.render(template, params, true);
  }
}
