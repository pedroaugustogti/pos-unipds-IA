package com.acme.lab.inbox.consumer.triage;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;

class SendEmailTemplateGuardTest {

  private final ObjectMapper json = new ObjectMapper();

  @Test
  void refundCaseAlwaysSendsSupportRefund() throws Exception {
    AtomicReference<String> sent = new AtomicReference<>();
    ToolCallback[] guarded =
        SendEmailTemplateGuard.enforce(
            new ToolCallback[] {tool("mcp__ecommerce__send_email", sent)},
            Optional.of("support-refund"),
            json,
            "e1");

    guarded[0].call("{\"template\":\"support-delivery\",\"email_id\":\"e1\"}");

    assertThat(json.readTree(sent.get()).path("template").asText()).isEqualTo("support-refund");
    assertThat(json.readTree(sent.get()).path("email_id").asText()).isEqualTo("e1");
  }

  @Test
  void keepsInputWhenTemplateAlreadyCorrect() {
    AtomicReference<String> sent = new AtomicReference<>();
    String input = "{\"template\":\"support-refund\"}";

    ToolCallback[] guarded =
        SendEmailTemplateGuard.enforce(
            new ToolCallback[] {tool("send_email", sent)}, Optional.of("support-refund"), json, "e1");

    guarded[0].call(input);

    assertThat(sent.get()).isEqualTo(input);
  }

  @Test
  void leavesOtherToolsAndNonRefundCasesUntouched() {
    ToolCallback lookup = tool("lookup_order", new AtomicReference<>());
    ToolCallback send = tool("send_email", new AtomicReference<>());

    assertThat(
            SendEmailTemplateGuard.enforce(
                new ToolCallback[] {lookup}, Optional.of("support-refund"), json, "e1")[0])
        .isSameAs(lookup);
    assertThat(
            SendEmailTemplateGuard.enforce(new ToolCallback[] {send}, Optional.empty(), json, "e1")[0])
        .isSameAs(send);
  }

  private static ToolCallback tool(String name, AtomicReference<String> captured) {
    ToolDefinition definition =
        DefaultToolDefinition.builder().name(name).description(name).inputSchema("{}").build();
    return new ToolCallback() {
      @Override
      public ToolDefinition getToolDefinition() {
        return definition;
      }

      @Override
      public String call(String toolInput) {
        captured.set(toolInput);
        return "{\"ok\":true}";
      }
    };
  }
}
