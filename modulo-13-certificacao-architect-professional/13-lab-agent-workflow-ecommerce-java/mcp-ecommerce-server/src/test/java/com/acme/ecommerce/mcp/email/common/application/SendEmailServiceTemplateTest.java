package com.acme.ecommerce.mcp.email.common.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettings;
import com.acme.ecommerce.mcp.email.common.config.EmailSendSettingsLoader;
import com.acme.ecommerce.mcp.email.common.delivery.ReplyMimeHeadersBuilder;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.inbound.SupportReplyCorrelator;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateVarsEnricher;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTransportConnection;
import com.acme.ecommerce.mcp.email.typed.shared.TypedEmailTemplateRegistry;
import com.acme.ecommerce.mcp.persistence.inbox.EmailReplyRepository;
import com.acme.ecommerce.mcp.persistence.inbox.EmailSendIdempotencyRepository;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailHelper;
import com.acme.ecommerce.mcp.purchase.email.PurchaseConfirmationEmailService;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailHelper;
import com.acme.ecommerce.mcp.refund.email.SupportRefundEmailService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Rejeições da seleção por enum acontecem antes de qualquer envio (sem transporte). */
class SendEmailServiceTemplateTest {

  private SendEmailService service;

  @BeforeEach
  void setUp() {
    AcmeMcpProperties properties = mock(AcmeMcpProperties.class);
    when(properties.emailFrom()).thenReturn("suporte@loja.example");
    SupportTemplateVarsEnricher enricher = mock(SupportTemplateVarsEnricher.class);
    when(enricher.enrich(anyString(), any(TemplateVars.class), anyString()))
        .thenAnswer(inv -> inv.getArgument(1));
    TypedEmailTemplateRegistry registry =
        new TypedEmailTemplateRegistry(
            List.of(
                new PurchaseConfirmationEmailService(new PurchaseConfirmationEmailHelper()),
                new SupportRefundEmailService(new SupportRefundEmailHelper())),
            properties,
            enricher,
            new JsonMapper());

    EmailSendSettingsLoader loader = mock(EmailSendSettingsLoader.class);
    when(loader.load())
        .thenReturn(
            new EmailSendSettings(
                EmailSendSettings.PROVIDER_FILE,
                "suporte@loja.example",
                null,
                null,
                null,
                null,
                null,
                false,
                Path.of("outbox")));

    service =
        new SendEmailService(
            loader,
            registry,
            mock(SupportReplyCorrelator.class),
            mock(EmailTransportConnection.class),
            mock(EmailSendIdempotencyRepository.class),
            mock(ReplyMimeHeadersBuilder.class),
            mock(EmailReplyRepository.class));
  }

  @Test
  void unknownTemplateIsRejectedBeforeSending() {
    SendEmailResult result =
        service.execute(
            new SendEmailCommand("a@x.com", "nao-existe", "{}", null, null, null, null, "k1"));

    assertFailure(result, "template inválido: nao-existe");
  }

  @Test
  void supportTemplateWithoutRequiredVarsIsRejected() {
    SendEmailResult result =
        service.execute(
            new SendEmailCommand("a@x.com", "support-refund", "{}", null, null, null, null, "k2"));

    assertFailure(result, "exige template_vars");
  }

  @Test
  void plainEmailWithoutSubjectOrBodyIsRejected() {
    SendEmailResult result =
        service.execute(new SendEmailCommand("a@x.com", null, null, null, null, null, null, "k3"));

    assertFailure(result, "subject e body são obrigatórios sem template");
  }

  @Test
  void invalidTemplateVarsJsonIsRejectedBeforeSending() {
    SendEmailResult result =
        service.execute(
            new SendEmailCommand(
                "a@x.com", "purchase-confirmation", "{nao-json", null, null, null, null, "k4"));

    assertThat(result).isInstanceOf(SendEmailResult.Failure.class);
    assertThat(result.ok()).isFalse();
  }

  private static void assertFailure(SendEmailResult result, String messagePart) {
    assertThat(result).isInstanceOf(SendEmailResult.Failure.class);
    assertThat(((SendEmailResult.Failure) result).message()).contains(messagePart);
  }
}
