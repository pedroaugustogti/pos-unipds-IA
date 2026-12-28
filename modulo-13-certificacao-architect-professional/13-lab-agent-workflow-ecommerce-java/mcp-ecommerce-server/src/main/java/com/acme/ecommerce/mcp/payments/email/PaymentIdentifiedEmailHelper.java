package com.acme.ecommerce.mcp.payments.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.payments.dto.PaymentIdentifiedEmailParams;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template PAYMENT_IDENTIFIED: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class PaymentIdentifiedEmailHelper {

  public PaymentIdentifiedEmailParams populate(Map<String, ?> data) {
    return new PaymentIdentifiedEmailParams(
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "order_total"),
        EmailTemplateUtil.text(data, "paid_at"),
        EmailTemplateUtil.text(data, "payment_method"),
        EmailTemplateUtil.text(data, "payment_status"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "transaction_ref"),
        EmailTemplateUtil.text(data, "items_html"));
  }

  public PaymentIdentifiedEmailStrategy strategy(PaymentIdentifiedEmailParams params) {
    return new PaymentIdentifiedEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.PAYMENT_IDENTIFIED);
    return EmailTemplateUtil.render(template, params, true);
  }
}
