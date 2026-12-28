package com.acme.ecommerce.mcp.payments.email;

import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.support.payment.PaymentTemplateVar;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import com.acme.ecommerce.mcp.payments.dto.SupportPaymentEmailParams;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Serviço do template SUPPORT_PAYMENT: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class SupportPaymentEmailService implements TypedEmailTemplate {

  private final SupportPaymentEmailHelper helper;

  public SupportPaymentEmailService(SupportPaymentEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_PAYMENT;
  }

  @Override
  public List<String> requiredVars() {
    return List.of(PaymentTemplateVar.PAYMENT_STATUS, PaymentTemplateVar.PAYMENT_AMOUNT, TemplateVar.CASE_ID.key(), TemplateVar.ORDER_NUMBER.key());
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
