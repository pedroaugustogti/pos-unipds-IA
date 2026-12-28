package com.acme.ecommerce.mcp.purchase.email;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import com.acme.ecommerce.mcp.purchase.dto.PurchaseConfirmationEmailParams;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Serviço do template PURCHASE_CONFIRMATION: compõe assunto, texto e HTML a partir dos parâmetros. */
@Service
public class PurchaseConfirmationEmailService implements TypedEmailTemplate {

  private final PurchaseConfirmationEmailHelper helper;

  public PurchaseConfirmationEmailService(PurchaseConfirmationEmailHelper helper) {
    this.helper = helper;
  }

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.PURCHASE_CONFIRMATION;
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
