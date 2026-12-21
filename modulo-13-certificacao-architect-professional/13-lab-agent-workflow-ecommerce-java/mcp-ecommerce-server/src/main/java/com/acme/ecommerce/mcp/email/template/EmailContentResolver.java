package com.acme.ecommerce.mcp.email.template;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.config.LabSingletonBean;
import com.acme.ecommerce.mcp.email.application.SendEmailCommand;
import com.acme.ecommerce.mcp.email.domain.ResolvedEmailContent;
import com.acme.ecommerce.mcp.email.support.EmailSendConstants;
import com.acme.ecommerce.mcp.email.support.enrich.SupportTemplateVarsEnricher;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
@LabSingletonBean
public class EmailContentResolver {

  private final AcmeMcpProperties properties;
  private final EmailTemplateRenderer templateRenderer;
  private final SupportTemplateVarsEnricher templateVarsEnricher;
  private final JsonMapper jsonMapper;

  public EmailContentResolver(
      AcmeMcpProperties properties,
      EmailTemplateRenderer templateRenderer,
      SupportTemplateVarsEnricher templateVarsEnricher,
      JsonMapper jsonMapper) {
    this.properties = properties;
    this.templateRenderer = templateRenderer;
    this.templateVarsEnricher = templateVarsEnricher;
    this.jsonMapper = jsonMapper;
  }

  public ResolveOutcome resolve(SendEmailCommand command) {
    String template = normalize(command.template());
    if (template == null) {
      return resolvePlainWithoutTemplate(command);
    }
    if (!templateRenderer.isKnownTemplate(template)) {
      return ResolveOutcome.rejected("template inválido: " + template);
    }
    return resolveFromTemplate(command, template);
  }

  private ResolveOutcome resolvePlainWithoutTemplate(SendEmailCommand command) {
    if (command.subject() == null || command.body() == null) {
      return ResolveOutcome.rejected("subject e body são obrigatórios sem template");
    }
    return ResolveOutcome.resolved(
        ResolvedEmailContent.plain(null, command.subject(), command.body()));
  }

  private ResolveOutcome resolveFromTemplate(SendEmailCommand command, String template) {
    Map<String, Object> vars;
    try {
      vars = parseTemplateVars(command.templateVarsJson());
    } catch (Exception e) {
      return ResolveOutcome.rejected(String.valueOf(e.getMessage()));
    }
    vars.putIfAbsent("store_name", EmailSendConstants.DEFAULT_STORE_NAME);
    vars.putIfAbsent("support_email", properties.emailFrom());
    vars = templateVarsEnricher.enrich(template, vars, command.to());
    List<String> missing = missingVars(template, vars);
    if (!missing.isEmpty()) {
      return ResolveOutcome.rejected(
          "template " + template + " exige template_vars: " + missing);
    }
    try {
      EmailTemplateRenderer.Rendered rendered = templateRenderer.render(template, vars);
      String subject = command.subject() != null ? command.subject() : rendered.subject();
      String body = command.body() != null ? command.body() : rendered.text();
      String html = command.body() != null ? null : rendered.html();
      return ResolveOutcome.resolved(
          ResolvedEmailContent.withHtml(template, subject, body, html));
    } catch (Exception e) {
      return ResolveOutcome.rejected(String.valueOf(e.getMessage()));
    }
  }

  private Map<String, Object> parseTemplateVars(String json) throws Exception {
    if (json == null || json.isBlank()) {
      return new HashMap<>();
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

  private static List<String> missingVars(String template, Map<String, Object> vars) {
    List<String> required = EmailSendConstants.TEMPLATE_REQUIRED_VARS.get(template);
    if (required == null) {
      return List.of();
    }
    return required.stream()
        .filter(k -> isBlank(vars.get(k)))
        .toList();
  }

  private static boolean isBlank(Object value) {
    return value == null || String.valueOf(value).trim().isEmpty();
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