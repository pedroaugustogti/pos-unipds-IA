package com.acme.ecommerce.mcp.refund.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import com.acme.ecommerce.mcp.refund.dto.PaymentRefundedEmailParams;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Serviço do template PAYMENT_REFUNDED: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class PaymentRefundedEmailService implements TypedEmailTemplate {

  private final PaymentRefundedEmailHelper helper;

  public PaymentRefundedEmailService(PaymentRefundedEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.PAYMENT_REFUNDED;
  }

  @Override
  public List<String> requiredVars() {
    return List.of();
  }

  @Override
  public EmailTemplateStrategy strategy(Map<String, ?> vars) {
    return helper.strategy(helper.populate(vars));
  }

  @Override
  public String renderHtml(EmailTemplateParams params) {
    return helper.merge(params);
  }
}
