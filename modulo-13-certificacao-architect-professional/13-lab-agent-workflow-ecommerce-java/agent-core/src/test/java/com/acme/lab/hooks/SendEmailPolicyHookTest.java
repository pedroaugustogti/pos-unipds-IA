package com.acme.lab.hooks;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class SendEmailPolicyHookTest {

  private final SendEmailPolicyHook hook = new SendEmailPolicyHook(new ObjectMapper());

  @Test
  void deniesWhenInboundNotLive() {
    var ctx = ToolExecutionContext.forRouter(false, "email-1");
    var denied =
        hook.beforeCall(
            "send_email",
            "{\"template\":\"support-refund\",\"email_id\":\"email-1\"}",
            ctx);
    assertTrue(denied.isPresent());
  }

  @Test
  void deniesPurchaseTemplate() {
    var ctx = ToolExecutionContext.forRouter(true, "email-1");
    var denied =
        hook.beforeCall(
            "send_email", "{\"template\":\"purchase-confirmation\"}", ctx);
    assertTrue(denied.isPresent());
  }

  @Test
  void allowsSupportTemplateWhenLive() {
    var ctx = ToolExecutionContext.forRouter(true, "550e8400-e29b-41d4-a716-446655440000");
    var denied =
        hook.beforeCall(
            "send_email",
            "{\"template\":\"support-payment\",\"email_id\":\"550e8400-e29b-41d4-a716-446655440000\"}",
            ctx);
    assertFalse(denied.isPresent());
  }
}