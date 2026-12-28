package com.acme.ecommerce.mcp.email.typed.shared;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.EmailSendConstants;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateVarsEnricher;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Seleciona o serviço tipado pelo {@link EmailTemplateType} (enum, não string) e prepara as
 * template_vars recebidas pela tool. A composição do e-mail é conduzida pelo SendEmailService.
 */
@Component
@LabSingletonBean
public class TypedEmailTemplateRegistry {

  private final Map<EmailTemplateType, TypedEmailTemplate> byType;
  private final AcmeMcpProperties properties;
  private final SupportTemplateVarsEnricher templateVarsEnricher;
  private final JsonMapper jsonMapper;

  public TypedEmailTemplateRegistry(
      List<TypedEmailTemplate> templates,
      AcmeMcpProperties properties,
      SupportTemplateVarsEnricher templateVarsEnricher,
      JsonMapper jsonMapper) {
    this.byType = new EnumMap<>(EmailTemplateType.class);
    for (TypedEmailTemplate template : templates) {
      if (byType.put(template.templateType(), template) != null) {
        throw new IllegalStateException("serviço duplicado para " + template.templateType());
      }
    }
    this.properties = properties;
    this.templateVarsEnricher = templateVarsEnricher;
    this.jsonMapper = jsonMapper;
  }

  /** Serviço tipado do enum informado. */
  public TypedEmailTemplate service(EmailTemplateType type) {
    TypedEmailTemplate service = byType.get(type);
    if (service == null) {
      throw new IllegalStateException("sem serviço de template para " + type);
    }
    return service;
  }

  /** template_vars do JSON, com os padrões da loja e enriquecidas pelo tipo de template. */
  public TemplateVars prepareVars(EmailTemplateType type, String json, String to) throws Exception {
    TemplateVars templateVars = TemplateVars.fromMap(parseTemplateVars(json));
    templateVars.putIfAbsent(TemplateVar.STORE_NAME, EmailSendConstants.DEFAULT_STORE_NAME);
    templateVars.putIfAbsent(TemplateVar.SUPPORT_EMAIL, properties.emailFrom());
    return templateVarsEnricher.enrich(type.templateId(), templateVars, to);
  }

  private Map<String, Object> parseTemplateVars(String json) throws Exception {
    if (json == null || json.isBlank()) {
      return new HashMap<>();
    }
    return jsonMapper.readValue(json, new TypeReference<>() {});
  }
}
