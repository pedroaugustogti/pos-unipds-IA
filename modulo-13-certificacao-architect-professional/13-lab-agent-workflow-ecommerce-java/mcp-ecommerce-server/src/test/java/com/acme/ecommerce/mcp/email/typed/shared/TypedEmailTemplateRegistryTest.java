package com.acme.ecommerce.mcp.email.typed.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.common.application.SendEmailCommand;
import com.acme.ecommerce.mcp.email.common.domain.ResolvedEmailContent;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateVarsEnricher;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplateRegistry.ResolveOutcome;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailHelper;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailService;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailHelper;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailService;
import java.util.List;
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
  void plainEmailWithoutTemplateKeepsSubjectAndBody() {
    ResolvedEmailContent content =
        resolved(new SendEmailCommand("a@x.com", null, null, "Oi", "Corpo", null, null, "k1"));

    assertThat(content.subject()).isEqualTo("Oi");
    assertThat(content.body()).isEqualTo("Corpo");
  }

  @Test
  void templateIsComposedByItsTypedService() {
    ResolvedEmailContent content =
        resolved(
            new SendEmailCommand(
                "a@x.com",
                "purchase-confirmation",
                "{\"order_number\":\"10001\"}",
                null,
                null,
                null,
                null,
                "k2"));

    assertThat(content.template()).isEqualTo("purchase-confirmation");
    assertThat(content.subject()).startsWith("Pedido 10001 confirmado");
    assertThat(content.html()).isNotBlank();
  }

  @Test
  void supportTemplateWithoutRequiredVarsIsRejected() {
    ResolveOutcome outcome =
        registry.resolve(
            new SendEmailCommand("a@x.com", "support-refund", "{}", null, null, null, null, "k3"));

    assertThat(outcome).isInstanceOf(ResolveOutcome.Rejected.class);
    assertThat(((ResolveOutcome.Rejected) outcome).message()).contains("exige template_vars");
  }

  @Test
  void unknownTemplateIsRejected() {
    ResolveOutcome outcome =
        registry.resolve(
            new SendEmailCommand("a@x.com", "nao-existe", "{}", null, null, null, null, "k4"));

    assertThat(outcome).isInstanceOf(ResolveOutcome.Rejected.class);
  }

  private ResolvedEmailContent resolved(SendEmailCommand command) {
    ResolveOutcome outcome = registry.resolve(command);
    assertThat(outcome).isInstanceOf(ResolveOutcome.Resolved.class);
    return ((ResolveOutcome.Resolved) outcome).content();
  }
}
