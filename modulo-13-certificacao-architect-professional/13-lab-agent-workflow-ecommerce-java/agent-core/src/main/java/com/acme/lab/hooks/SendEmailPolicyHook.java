package com.acme.lab.hooks;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Paridade regras router: reply-only, templates support-*, inbound.live. */
@Component
public class SendEmailPolicyHook implements ToolHook {

  private static final Set<String> SUPPORT_TEMPLATES =
      Set.of("support-delivery", "support-refund", "support-payment");

  private final ObjectMapper objectMapper;

  public SendEmailPolicyHook(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public Optional<String> beforeCall(
      String toolName, String toolInputJson, ToolExecutionContext context) {
    if (!"send_email".equals(toolName)) {
      return Optional.empty();
    }
    Map<String, Object> input = parse(toolInputJson);
    String template = str(input.get("template"));
    if (template != null && template.startsWith("purchase-")) {
      return deny("purchase-confirmation não permitido no fluxo de suporte");
    }
    if (template != null && !SUPPORT_TEMPLATES.contains(template) && !template.isBlank()) {
      return deny("template não permitido: " + template);
    }
    Boolean live = context.inboundLive();
    if (live != null && !live) {
      return deny("inbound.live=false: send_email reply-only exige roteamento real");
    }
    String emailId = str(input.get("email_id"));
    if ((emailId == null || emailId.isBlank()) && context.emailId() != null) {
      emailId = context.emailId();
    }
    if (live != null && live && (emailId == null || emailId.isBlank())) {
      return deny("send_email exige email_id do brief");
    }
    return Optional.empty();
  }

  private Optional<String> deny(String message) {
    try {
      return Optional.of(objectMapper.writeValueAsString(Map.of("ok", false, "error", message)));
    } catch (Exception e) {
      return Optional.of("{\"ok\":false,\"error\":\"send_email_denied\"}");
    }
  }

  private Map<String, Object> parse(String json) {
    try {
      return objectMapper.readValue(json, new TypeReference<>() {});
    } catch (Exception e) {
      return Map.of();
    }
  }

  private static String str(Object o) {
    return o != null ? String.valueOf(o).trim() : null;
  }
}