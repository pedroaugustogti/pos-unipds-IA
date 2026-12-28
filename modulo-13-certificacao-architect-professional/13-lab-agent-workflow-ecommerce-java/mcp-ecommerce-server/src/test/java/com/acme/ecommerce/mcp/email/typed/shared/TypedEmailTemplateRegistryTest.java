package com.acme.ecommerce.mcp.email.typed.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateVarsEnricher;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailHelper;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailService;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailHelper;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TypedEmailTemplateRegistryTest {

  private TypedEmailTemplateRegistry registry;

  @BeforeEach
  void setUp() {
    AcmeMcpProperties properties = mock(AcmeMcpProperties.class);
    when(properties.emailFrom()).thenReturn("suporte@loja.example");
    SupportTemplateVarsEnricher enricher = mock(SupportTemplateVarsEnricher.class);
    when(enricher.enrich(anyString(), any(TemplateVars.class), anyString()))
        .thenAnswer(inv -> inv.getArgument(1));
    registry =
        new TypedEmailTemplateRegistry(
            List.of(
                new PurchaseConfirmationEmailService(new PurchaseConfirmationEmailHelper()),
                new SupportRefundEmailService(new SupportRefundEmailHelper())),
            properties,
            enricher,
            new JsonMapper());
  }

  @Test
  void serviceIsSelectedByEnum() {
    assertThat(registry.service(EmailTemplateType.PURCHASE_CONFIRMATION))
        .isInstanceOf(PurchaseConfirmationEmailService.class);
    assertThat(registry.service(EmailTemplateType.SUPPORT_REFUND))
        .isInstanceOf(SupportRefundEmailService.class);
  }

  @Test
  void typeWithoutRegisteredServiceFails() {
    assertThatThrownBy(() -> registry.service(EmailTemplateType.PAYMENT_REFUNDED))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("PAYMENT_REFUNDED");
  }

  @Test
  void duplicateServiceForSameTypeIsRejectedAtStartup() {
    assertThatThrownBy(
            () ->
                new TypedEmailTemplateRegistry(
                    List.of(
                        new PurchaseConfirmationEmailService(new PurchaseConfirmationEmailHelper()),
                        new PurchaseConfirmationEmailService(new PurchaseConfirmationEmailHelper())),
                    mock(AcmeMcpProperties.class),
                    mock(SupportTemplateVarsEnricher.class),
                    new JsonMapper()))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void strategyFromVarsGivesSubjectAndHtmlWithParamsReplaced() {
    TypedEmailTemplate service = registry.service(EmailTemplateType.PURCHASE_CONFIRMATION);

    EmailTemplateStrategy strategy = service.strategy(Map.of("order_number", "10001"));
    EmailTemplateParams params = strategy.getParams();
    String subject = EmailTemplateUtil.render(strategy.subjectTemplate(), params, false);
    String html = service.renderHtml(params);

    assertThat(subject).startsWith("Pedido 10001 confirmado");
    assertThat(html).contains("10001").doesNotContain("{{order_number}}");
  }

  @Test
  void prepareVarsAddsStoreDefaultsAndParsesJson() throws Exception {
    TemplateVars vars =
        registry.prepareVars(
            EmailTemplateType.PURCHASE_CONFIRMATION, "{\"order_number\":\"10001\"}", "a@x.com");

    assertThat(vars.get("order_number")).isEqualTo("10001");
    assertThat(vars.get("support_email")).isEqualTo("suporte@loja.example");
    assertThat(vars.get("store_name")).isNotBlank();
  }

  @Test
  void requiredVarsAreReportedBlankForSupportTemplate() throws Exception {
    TemplateVars vars = registry.prepareVars(EmailTemplateType.SUPPORT_REFUND, "{}", "a@x.com");

    List<String> missing =
        registry.service(EmailTemplateType.SUPPORT_REFUND).requiredVars().stream()
            .filter(vars::isBlankKey)
            .toList();
    assertThat(missing).isNotEmpty();
  }
}
