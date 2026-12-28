package com.acme.ecommerce.mcp.purchase.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.purchase.dto.PurchaseConfirmationEmailParams;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template PURCHASE_CONFIRMATION: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class PurchaseConfirmationEmailHelper {

  public PurchaseConfirmationEmailParams populate(Map<String, ?> data) {
    return new PurchaseConfirmationEmailParams(
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_date"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "order_total"),
        EmailTemplateUtil.text(data, "payment_method"),
        EmailTemplateUtil.text(data, "payment_status"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "items_html"));
  }

  public PurchaseConfirmationEmailStrategy strategy(PurchaseConfirmationEmailParams params) {
    return new PurchaseConfirmationEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.PURCHASE_CONFIRMATION);
    return EmailTemplateUtil.render(template, params, true);
  }
}
