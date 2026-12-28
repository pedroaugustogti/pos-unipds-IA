package com.acme.ecommerce.mcp.refund.email;

import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.support.refund.RefundTemplateVar;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import com.acme.ecommerce.mcp.refund.dto.SupportRefundEmailParams;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Serviço do template SUPPORT_REFUND: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class SupportRefundEmailService implements TypedEmailTemplate {

  private final SupportRefundEmailHelper helper;

  public SupportRefundEmailService(SupportRefundEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_REFUND;
  }

  @Override
  public List<String> requiredVars() {
    return List.of(RefundTemplateVar.REFUND_STATUS, RefundTemplateVar.REFUND_AMOUNT, RefundTemplateVar.REFUND_REASON, TemplateVar.CASE_ID.key(), TemplateVar.ORDER_NUMBER.key());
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
