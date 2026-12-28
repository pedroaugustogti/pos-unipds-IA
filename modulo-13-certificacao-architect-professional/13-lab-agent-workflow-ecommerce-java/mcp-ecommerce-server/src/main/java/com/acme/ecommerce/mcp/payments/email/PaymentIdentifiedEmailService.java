package com.acme.ecommerce.mcp.payments.email;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;

/** Serviço do template PAYMENT_IDENTIFIED: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class PaymentIdentifiedEmailService implements TypedEmailTemplate {

  private final PaymentIdentifiedEmailHelper helper;

  public PaymentIdentifiedEmailService(PaymentIdentifiedEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.PAYMENT_IDENTIFIED;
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
