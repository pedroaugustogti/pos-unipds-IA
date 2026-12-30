package com.acme.ecommerce.mcp.email.support.missingorder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SupportMissingOrderEmailServiceTest {

  private final SupportMissingOrderEmailService service = new SupportMissingOrderEmailService();

  @Test
  void rendersFixedRequestForOrderNumberWithoutLeftoverPlaceholders() {
    var strategy =
        service.strategy(
            Map.of("store_name", "Loja Teste", "support_email", "suporte@example.com", "case_id", "e1"));

    String html = service.renderHtml(strategy.getParams());

    assertTrue(html.contains("número do pedido"));
    assertTrue(html.contains("Loja Teste"));
    assertFalse(html.contains("{{"));
    assertTrue(service.templateType() == EmailTemplateType.SUPPORT_MISSING_ORDER);
  }

  @Test
  void requiresCaseIdOnly() {
    assertTrue(service.requiredVars().contains("case_id"));
  }
}
