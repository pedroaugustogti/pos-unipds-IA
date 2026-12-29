package com.acme.lab.inbox.consumer.triage;

import com.acme.lab.eval.reliability.RouterToolCall;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Arrays;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * Garante em código o template de {@code send_email} exigido pelo intent do caso: se o modelo
 * pedir outro template, a chamada segue com o template correto e a correção vai para o log.
 */
final class SendEmailTemplateGuard {

  private static final Logger log = LoggerFactory.getLogger(SendEmailTemplateGuard.class);
  private static final String SEND_EMAIL = "send_email";
  private static final String TEMPLATE = "template";

  private SendEmailTemplateGuard() {}

  static ToolCallback[] enforce(
      ToolCallback[] tools, Optional<String> requiredTemplate, ObjectMapper json, String emailId) {
    if (requiredTemplate.isEmpty()) {
      return tools;
    }
    return Arrays.stream(tools)
        .map(tool -> isSendEmail(tool) ? guard(tool, requiredTemplate.get(), json, emailId) : tool)
        .toArray(ToolCallback[]::new);
  }

  private static ToolCallback guard(
      ToolCallback tool, String template, ObjectMapper json, String emailId) {
    return new Guarded(tool, template, json, emailId);
  }

  private static boolean isSendEmail(ToolCallback tool) {
    return SEND_EMAIL.equals(RouterToolCall.shortTool(tool.getToolDefinition().name()));
  }

  private record Guarded(ToolCallback delegate, String template, ObjectMapper json, String emailId)
      implements ToolCallback {

    @Override
    public ToolDefinition getToolDefinition() {
      return delegate.getToolDefinition();
    }

    @Override
    public String call(String toolInput) {
      return delegate.call(withRequiredTemplate(toolInput));
    }

    private String withRequiredTemplate(String toolInput) {
      try {
        ObjectNode input = (ObjectNode) json.readTree(toolInput);
        String requested = input.path(TEMPLATE).asText(null);
        if (template.equals(requested)) {
          return toolInput;
        }
        input.put(TEMPLATE, template);
        log.warn(
            "send_email_template_corrected emailId={} requested={} enforced={}",
            emailId,
            requested,
            template);
        return json.writeValueAsString(input);
      } catch (Exception e) {
        // Entrada que não é objeto JSON: o MCP recusa sozinho; não inventar payload.
        return toolInput;
      }
    }
  }
}
