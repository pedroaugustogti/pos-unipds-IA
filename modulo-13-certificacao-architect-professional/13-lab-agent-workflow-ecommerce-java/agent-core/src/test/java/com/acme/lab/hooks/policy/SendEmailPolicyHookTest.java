package com.acme.lab.hooks.policy;

import com.acme.lab.hooks.context.ToolExecutionContext;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class SendEmailPolicyHookTest {

  private final SendEmailPolicyHook hook = new SendEmailPolicyHook(new ObjectMapper());

  @Test
  void deniesWithoutEmailId() {
    var ctx = ToolExecutionContext.forRouter(null);
    var denied =
        hook.beforeCall("send_email", "{\"template\":\"support-refund\"}", ctx);
    assertTrue(denied.isPresent());
  }

  @Test
  void deniesPurchaseTemplate() {
    var ctx = ToolExecutionContext.forRouter("email-1");
    var denied =
        hook.beforeCall(
            "send_email", "{\"template\":\"purchase-confirmation\"}", ctx);
    assertTrue(denied.isPresent());
  }

  @Test
  void allowsSupportTemplateWithEmailId() {
    var ctx = ToolExecutionContext.forRouter("550e8400-e29b-41d4-a716-446655440000");
    var denied =
        hook.beforeCall(
            "send_email",
            "{\"template\":\"support-payment\",\"email_id\":\"550e8400-e29b-41d4-a716-446655440000\"}",
            ctx);
    assertFalse(denied.isPresent());
  }
}