package com.acme.ecommerce.mcp.delivery.email;

import com.acme.ecommerce.mcp.delivery.dto.SupportDeliveryEmailParams;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailContent;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Serviço do template SUPPORT_DELIVERY: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class SupportDeliveryEmailService implements TypedEmailTemplate {

  private final SupportDeliveryEmailHelper helper;

  public SupportDeliveryEmailService(SupportDeliveryEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_DELIVERY;
  }

  @Override
  public List<String> requiredVars() {
    return List.of(TemplateVar.CASE_ID.key(), TemplateVar.ORDER_NUMBER.key());
  }

  @Override
  public TypedEmailContent compose(Map<String, ?> vars) {
    SupportDeliveryEmailParams params = helper.populate(vars);
    EmailTemplateStrategy strategy = helper.strategy(params);
    String subject = EmailTemplateUtil.render(strategy.subjectTemplate(), params, false);
    String html = helper.merge(params);
    return new TypedEmailContent(subject, EmailTemplateUtil.toText(html), html);
  }
}
