package com.acme.ecommerce.mcp.email.support.missingreason;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SupportMissingReasonEmailServiceTest {

  private final SupportMissingReasonEmailService service = new SupportMissingReasonEmailService();

  @Test
  void rendersFixedRequestForOrderNumberWithoutLeftoverPlaceholders() {
    var strategy =
        service.strategy(
            Map.of("store_name", "Loja Teste", "support_email", "suporte@example.com", "case_id", "e1"));

    String html = service.renderHtml(strategy.getParams());

    assertTrue(html.contains("o motivo não ficou claro"));
    assertTrue(html.contains("Loja Teste"));
    assertFalse(html.contains("{{"));
    assertTrue(service.templateType() == EmailTemplateType.SUPPORT_MISSING_REASON);
  }

  @Test
  void requiresCaseIdOnly() {
    assertTrue(service.requiredVars().contains("case_id"));
  }
}
