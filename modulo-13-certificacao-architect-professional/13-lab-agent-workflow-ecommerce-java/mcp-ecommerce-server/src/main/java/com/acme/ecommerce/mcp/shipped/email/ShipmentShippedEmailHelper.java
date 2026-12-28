package com.acme.ecommerce.mcp.shipped.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.shipped.dto.ShipmentShippedEmailParams;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template SHIPMENT_SHIPPED: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class ShipmentShippedEmailHelper {

  public ShipmentShippedEmailParams populate(Map<String, ?> data) {
    return new ShipmentShippedEmailParams(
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

  public ShipmentShippedEmailStrategy strategy(ShipmentShippedEmailParams params) {
    return new ShipmentShippedEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.SHIPMENT_SHIPPED);
    return EmailTemplateUtil.render(template, params, true);
  }
}
