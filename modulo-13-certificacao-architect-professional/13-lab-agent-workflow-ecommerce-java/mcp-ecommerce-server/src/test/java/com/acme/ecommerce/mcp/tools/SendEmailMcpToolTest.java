package com.acme.ecommerce.mcp.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.ecommerce.mcp.EcommerceMcpApplication;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettings;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/** {@code mvn verify}: provider=file, sem Cloudflare. */
@SpringBootTest(classes = EcommerceMcpApplication.class)
@TestPropertySource(properties = "acme.mcp.email-send.provider=file")
class SendEmailMcpToolTest {

  @Autowired private EcommerceMcpTools tools;

  @Test
  void sendEmailToOutboxWithoutCloudflare() {
    String templateVars =
        """
        {"customer_name":"Pedro","order_number":"LAB-001","order_date":"21/12/2025","total":"R$ 99,00"}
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
            "mcp-file-" + System.currentTimeMillis());

    assertTrue(Boolean.TRUE.equals(result.get("ok")), () -> String.valueOf(result));
    assertEquals(EmailSendSettings.PROVIDER_FILE, result.get("provider"));
    assertFalse(Boolean.TRUE.equals(result.get("fallback")), () -> String.valueOf(result));
    assertTrue(result.get("outbox_path") != null);
  }
}