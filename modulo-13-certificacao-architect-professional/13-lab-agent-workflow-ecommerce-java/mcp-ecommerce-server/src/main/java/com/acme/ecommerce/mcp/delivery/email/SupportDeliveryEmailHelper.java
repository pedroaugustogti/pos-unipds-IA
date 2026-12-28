package com.acme.ecommerce.mcp.delivery.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.delivery.dto.SupportDeliveryEmailParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template SUPPORT_DELIVERY: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class SupportDeliveryEmailHelper {

  public SupportDeliveryEmailParams populate(Map<String, ?> data) {
    return new SupportDeliveryEmailParams(
        EmailTemplateUtil.text(data, "assessment"),
        EmailTemplateUtil.text(data, "case_id"),
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "order_payment_status"),
        EmailTemplateUtil.text(data, "order_status"),
        EmailTemplateUtil.text(data, "order_total"),
        EmailTemplateUtil.text(data, "shipment_status"),
        EmailTemplateUtil.text(data, "sla_days"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "tracking_code"),
        EmailTemplateUtil.text(data, "order_items_rows"));
  }

  public SupportDeliveryEmailStrategy strategy(SupportDeliveryEmailParams params) {
    return new SupportDeliveryEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.SUPPORT_DELIVERY);
    return EmailTemplateUtil.render(template, params, true);
  }
}
