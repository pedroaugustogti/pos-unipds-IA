package com.acme.ecommerce.mcp.email.typed.shared;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.common.EmailSendConstants;
import com.acme.ecommerce.mcp.email.common.application.SendEmailCommand;
import com.acme.ecommerce.mcp.email.common.domain.ResolvedEmailContent;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateVarsEnricher;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Roteia o send_email para o serviço tipado do template (pelo templateId) e monta o conteúdo.
 * Sem template, usa assunto e corpo informados pelo chamador.
 */
@Component
@LabSingletonBean
public class TypedEmailTemplateRegistry {

  private final Map<String, TypedEmailTemplate> byId;
  private final AcmeMcpProperties properties;
  private final SupportTemplateVarsEnricher templateVarsEnricher;
  private final JsonMapper jsonMapper;

  public TypedEmailTemplateRegistry(
      List<TypedEmailTemplate> templates,
      AcmeMcpProperties properties,
      SupportTemplateVarsEnricher templateVarsEnricher,
      JsonMapper jsonMapper) {
    this.byId =
        templates.stream()
            .collect(
                Collectors.toUnmodifiableMap(TypedEmailTemplate::templateId, Function.identity()));
    this.properties = properties;
    this.templateVarsEnricher = templateVarsEnricher;
    this.jsonMapper = jsonMapper;
  }

  public ResolveOutcome resolve(SendEmailCommand command) {
    String template = normalize(command.template());
    if (template == null) {
      return resolvePlainWithoutTemplate(command);
    }
    TypedEmailTemplate service = byId.get(template);
    if (service == null) {
      return ResolveOutcome.rejected("template inválido: " + template);
    }
    return resolveFromTemplate(command, service);
  }

  private ResolveOutcome resolvePlainWithoutTemplate(SendEmailCommand command) {
    if (command.subject() == null || command.body() == null) {
      return ResolveOutcome.rejected("subject e body são obrigatórios sem template");
    }
    return ResolveOutcome.resolved(
        ResolvedEmailContent.plain(null, command.subject(), command.body()));
  }

  private ResolveOutcome resolveFromTemplate(SendEmailCommand command, TypedEmailTemplate service) {
    String template = service.templateId();
    Map<String, Object> vars;
    try {
      vars = parseTemplateVars(command.templateVarsJson());
    } catch (Exception e) {
      return ResolveOutcome.rejected(String.valueOf(e.getMessage()));
    }
    TemplateVars templateVars = TemplateVars.fromMap(vars);
    templateVars.putIfAbsent(TemplateVar.STORE_NAME, EmailSendConstants.DEFAULT_STORE_NAME);
    templateVars.putIfAbsent(TemplateVar.SUPPORT_EMAIL, properties.emailFrom());
    templateVars = templateVarsEnricher.enrich(template, templateVars, command.to());
    List<String> missing =
        service.requiredVars().stream().filter(templateVars::isBlankKey).toList();
    if (!missing.isEmpty()) {
      return ResolveOutcome.rejected("template " + template + " exige template_vars: " + missing);
    }
    try {
      TypedEmailContent composed = service.compose(templateVars.toMap());
      String subject = command.subject() != null ? command.subject() : composed.subject();
      String body = command.body() != null ? command.body() : composed.text();
      String html = command.body() != null ? null : composed.html();
      return ResolveOutcome.resolved(
          ResolvedEmailContent.withHtml(template, subject, body, html));
    } catch (RuntimeException e) {
      return ResolveOutcome.rejected(String.valueOf(e.getMessage()));
    }
  }

  private Map<String, Object> parseTemplateVars(String json) throws Exception {
    if (json == null || json.isBlank()) {
      return new java.util.HashMap<>();
    }
    return jsonMapper.readValue(json, new TypeReference<>() {});
  }

  private static String normalize(String template) {
    if (template == null) {
      return null;
    }
    String trimmed = template.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  public sealed interface ResolveOutcome permits ResolveOutcome.Resolved, ResolveOutcome.Rejected {

    record Resolved(ResolvedEmailContent content) implements ResolveOutcome {}

    record Rejected(String message) implements ResolveOutcome {}

    static Resolved resolved(ResolvedEmailContent content) {
      return new Resolved(content);
    }

    static Rejected rejected(String message) {
      return new Rejected(message);
    }
  }
}
