package com.acme.ecommerce.mcp.email.support.missingorder;

import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateLoader;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateParams;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateStrategy;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateUtil;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Template SUPPORT_MISSING_ORDER: pede ao cliente o número do pedido na resposta do e-mail. Texto
 * fixo, sem LLM; só depende de store_name, support_email e case_id.
 */
@Service
public class SupportMissingOrderEmailService implements TypedEmailTemplate {

  static final String SUBJECT = "Informe o número do seu pedido · {{store_name}}";

  @Override
  public EmailTemplateType templateType() {
    return EmailTemplateType.SUPPORT_MISSING_ORDER;
  }

  @Override
  public List<String> requiredVars() {
    return List.of(TemplateVar.CASE_ID.key());
  }

  @Override
  public EmailTemplateStrategy strategy(Map<String, ?> vars) {
    MissingOrderEmailParams params =
        new MissingOrderEmailParams(
            EmailTemplateUtil.text(vars, TemplateVar.STORE_NAME.key()),
            EmailTemplateUtil.text(vars, TemplateVar.SUPPORT_EMAIL.key()));
    return new EmailTemplateStrategy() {
      @Override
      public EmailTemplateType templateType() {
        return EmailTemplateType.SUPPORT_MISSING_ORDER;
      }

      @Override
      public String subjectTemplate() {
        return SUBJECT;
      }

      @Override
      public EmailTemplateParams getParams() {
        return params;
      }
    };
  }

  @Override
  public String renderHtml(EmailTemplateParams params) {
    return EmailTemplateUtil.render(
        EmailTemplateLoader.load(EmailTemplateType.SUPPORT_MISSING_ORDER), params, true);
  }

  /** Parâmetros do HTML: só a loja e o e-mail de suporte. */
  record MissingOrderEmailParams(String storeName, String supportEmail) implements EmailTemplateParams {
    @Override
    public Map<String, String> placeholders() {
      return Map.of("store_name", storeName, "support_email", supportEmail);
    }
  }
}
