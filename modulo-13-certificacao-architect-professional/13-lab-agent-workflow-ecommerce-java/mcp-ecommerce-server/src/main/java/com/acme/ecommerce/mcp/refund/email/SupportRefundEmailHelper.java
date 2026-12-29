package com.acme.ecommerce.mcp.refund.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.email.typed.shared.OrderSummaryParams;
import com.acme.ecommerce.mcp.refund.dto.RefundGuidanceParams;
import com.acme.ecommerce.mcp.refund.dto.SupportRefundEmailParams;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Helper do template SUPPORT_REFUND: popula o DTO e mescla com o HTML carregado do resource. */
@Component
public class SupportRefundEmailHelper {

  public SupportRefundEmailParams populate(Map<String, ?> data) {
    return new SupportRefundEmailParams(
        EmailTemplateUtil.text(data, "case_id"),
        EmailTemplateUtil.text(data, "customer_email"),
        EmailTemplateUtil.text(data, "customer_name"),
        EmailTemplateUtil.text(data, "order_number"),
        EmailTemplateUtil.text(data, "refund_amount"),
        EmailTemplateUtil.text(data, "refund_reason"),
        EmailTemplateUtil.text(data, "refund_status"),
        EmailTemplateUtil.text(data, "store_name"),
        EmailTemplateUtil.text(data, "support_email"),
        EmailTemplateUtil.text(data, "support_message"),
        OrderSummaryParams.from(data),
        RefundGuidanceParams.from(data));
  }

  public SupportRefundEmailStrategy strategy(SupportRefundEmailParams params) {
    return new SupportRefundEmailStrategy(params);
  }

  public String merge(EmailTemplateParams params) {
    String template = EmailTemplateLoader.load(EmailTemplateType.SUPPORT_REFUND);
    return EmailTemplateUtil.render(template, params, true);
  }
}
