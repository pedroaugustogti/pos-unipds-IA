package com.acme.ecommerce.mcp.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.ecommerce.mcp.EcommerceMcpApplication;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettings;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Live Cloudflare REST — opt-in:
 * {@code set ACME_MCP_EMAIL_SMOKE_LIVE=1} + token válido em {@code local/application-secrets.yml}.
 */
@SpringBootTest(classes = EcommerceMcpApplication.class)
@EnabledIfEnvironmentVariable(named = "ACME_MCP_EMAIL_SMOKE_LIVE", matches = "1")
class SendEmailMcpToolSmokeTest {

  @Autowired private EcommerceMcpTools tools;

  @Test
  void sendEmailViaCloudflareRest() {
    String templateVars =
        """
        {"customer_name":"Pedro","order_number":"LAB-SMOKE-001","order_date":"21/12/2025","total":"R$ 99,00"}
        """;
    Map<String, Object> result =
        tools.sendEmail(
            "pedroaugusto.gti@gmail.com",
            "purchase-confirmation",
            templateVars.trim(),
            null,
            null,
            null,
            null,
            "mcp-rest-smoke-" + System.currentTimeMillis());

    assertTrue(Boolean.TRUE.equals(result.get("ok")), () -> String.valueOf(result));
    assertEquals("sent", result.get("status"), () -> String.valueOf(result));
    assertEquals(EmailSendSettings.PROVIDER_CLOUDFLARE, result.get("provider"));
    assertFalse(Boolean.TRUE.equals(result.get("fallback")), () -> String.valueOf(result));

    System.out.println(
        "send_email REST ok delivered=" + result.get("delivered") + " message_id=" + result.get("message_id"));
  }
}