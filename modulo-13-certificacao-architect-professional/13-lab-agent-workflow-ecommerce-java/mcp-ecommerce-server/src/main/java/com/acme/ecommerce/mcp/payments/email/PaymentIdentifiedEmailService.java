package com.acme.ecommerce.mcp.payments.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailContent;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import com.acme.ecommerce.mcp.payments.dto.PaymentIdentifiedEmailParams;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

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
  public TypedEmailContent compose(Map<String, ?> vars) {
    PaymentIdentifiedEmailParams params = helper.populate(vars);
    EmailTemplateStrategy strategy = helper.strategy(params);
    String subject = EmailTemplateUtil.render(strategy.subjectTemplate(), params, false);
    String html = helper.merge(params);
    return new TypedEmailContent(subject, EmailTemplateUtil.toText(html), html);
  }
}
