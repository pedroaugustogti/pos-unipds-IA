package com.acme.ecommerce.mcp.refund.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.refund.dto.PaymentRefundedEmailParams;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template PAYMENT_REFUNDED: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class PaymentRefundedEmailHelper {

  public PaymentRefundedEmailParams populate(Map<String, ?> data) {
    return new PaymentRefundedEmailParams(
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "payment_method"),
        EmailTemplateUtil.text(data, "payment_status"),
        EmailTemplateUtil.text(data, "refund_amount"),
        EmailTemplateUtil.text(data, "refund_scope_label"),
        EmailTemplateUtil.text(data, "refund_scope"),
        EmailTemplateUtil.text(data, "refunded_at"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "transaction_id"),
        EmailTemplateUtil.text(data, "transaction_ref"),
        EmailTemplateUtil.text(data, "items_html"));
  }

  public PaymentRefundedEmailStrategy strategy(PaymentRefundedEmailParams params) {
    return new PaymentRefundedEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.PAYMENT_REFUNDED);
    return EmailTemplateUtil.render(template, params, true);
  }
}
