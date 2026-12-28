package com.acme.ecommerce.mcp.payments.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.payments.dto.SupportPaymentEmailParams;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template SUPPORT_PAYMENT: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class SupportPaymentEmailHelper {

  public SupportPaymentEmailParams populate(Map<String, ?> data) {
    return new SupportPaymentEmailParams(
        EmailTemplateUtil.text(data, "case_id"),
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "payment_amount"),
        EmailTemplateUtil.text(data, "payment_method"),
        EmailTemplateUtil.text(data, "payment_status"),
        EmailTemplateUtil.text(data, "payment_transaction_id"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "support_message"));
  }

  public SupportPaymentEmailStrategy strategy(SupportPaymentEmailParams params) {
    return new SupportPaymentEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.SUPPORT_PAYMENT);
    return EmailTemplateUtil.render(template, params, true);
  }
}
