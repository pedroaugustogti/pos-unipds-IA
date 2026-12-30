package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.email.delivery.EmailDeliveryRequest;
import com.acme.lab.email.delivery.EmailDeliveryResult;
import com.acme.lab.email.delivery.EmailDeliverySettings;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RefundApprovalNotifierTest {

  private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

  private static RefundApprovalSummary summary() {
    return new RefundApprovalSummary(
        "10005", "R$ 200,00", "Novo", "Pago", "Aguardando envio", "R$ 150,00", "BRL", "defect",
        "Vaso chegou trincado na entrega", "c***@example.com", "30/12/2026 10:00",
        List.of(new RefundApprovalSummary.Item("Vaso <azul>", 1, "R$ 200,00")),
        List.of(),
        List.of());
  }

  private static RefundApprovalNotifier notifier(String base, EmailDeliveryGateway gateway) {
    AcmeMcpProperties mcp = mock(AcmeMcpProperties.class);
    when(mcp.emailFrom()).thenReturn("suporte@guardiaofamilia.com.br");
    RefundApprovalProperties props =
        new RefundApprovalProperties(List.of("aprovador@example.com"), base, "Acme Commerce", "x".repeat(40));
    return new RefundApprovalNotifier(gateway, props, mcp);
  }

  @Test
  void localhostIsRefusedForApprovalLink() {
    assertThatThrownBy(() -> notifier("http://localhost:8095", mock(EmailDeliveryGateway.class)).confirmationUrl(ID, "t", "r"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("localhost");
  }

  @Test
  void approvalLinkUsesPublicDomainAndRequestId() {
    String url = notifier("https://aprovacao.guardiaofamilia.com.br/", mock(EmailDeliveryGateway.class))
        .confirmationUrl(ID, "tok123", "rej456");

    assertThat(url).isEqualTo("https://aprovacao.guardiaofamilia.com.br/approvals/" + ID + "?a=tok123&r=rej456");
  }

  @Test
  void renderedEmailUsesStandardTemplateAndEscapesValues() throws Exception {
    String html = notifier("https://aprovacao.guardiaofamilia.com.br", mock(EmailDeliveryGateway.class))
        .render(summary(), "https://aprovacao.guardiaofamilia.com.br/approvals/x?t=y");

    assertThat(html).contains("Reembolso acima do limite automático").contains("R$ 150,00");
    assertThat(html).contains("Aprovar reembolso").contains("Recusar reembolso");
    assertThat(html).contains("Vaso &lt;azul&gt;").doesNotContain("Vaso <azul>");
    assertThat(html).doesNotContain("{{");
  }

  @Test
  void fallbackToFileIsNotTreatedAsSent() throws Exception {
    EmailDeliveryGateway gateway = mock(EmailDeliveryGateway.class);
    EmailDeliveryResult fileFallback =
        new EmailDeliveryResult(
            EmailDeliverySettings.PROVIDER_FILE, "m1", "/tmp/x.eml", true, "timeout", List.of(), null);
    when(gateway.deliver(any(EmailDeliveryRequest.class))).thenReturn(fileFallback);

    assertThatThrownBy(() -> notifier("https://aprovacao.guardiaofamilia.com.br", gateway)
            .send(summary(), ID, "aprovador@example.com", "https://aprovacao.guardiaofamilia.com.br/x"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("não confirmado");
  }

  @Test
  void cloudflareConfirmationReturnsMessageId() throws Exception {
    EmailDeliveryGateway gateway = mock(EmailDeliveryGateway.class);
    EmailDeliveryResult cloudflare =
        new EmailDeliveryResult(
            EmailDeliverySettings.PROVIDER_CLOUDFLARE, "cf-123", null, false, null, List.of(), null);
    when(gateway.deliver(any(EmailDeliveryRequest.class))).thenReturn(cloudflare);

    String messageId = notifier("https://aprovacao.guardiaofamilia.com.br", gateway)
        .send(summary(), ID, "aprovador@example.com", "https://aprovacao.guardiaofamilia.com.br/x");

    assertThat(messageId).isEqualTo("cf-123");
  }
}
