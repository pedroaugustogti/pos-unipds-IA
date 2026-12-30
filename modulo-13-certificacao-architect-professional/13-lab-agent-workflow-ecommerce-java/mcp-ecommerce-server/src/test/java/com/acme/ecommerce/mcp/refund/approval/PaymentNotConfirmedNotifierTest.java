package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.lab.email.delivery.EmailDeliveryGateway;
import com.acme.lab.email.delivery.EmailDeliveryResult;
import com.acme.lab.email.delivery.EmailDeliverySettings;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Aviso padrão de pagamento não confirmado: template fixo, uma vez por caso, com reserva persistente. */
class PaymentNotConfirmedNotifierTest {

  private static RefundApprovalProperties props() {
    return new RefundApprovalProperties(
        List.of(), "https://aprovacao.guardiaofamilia.com.br", "Acme Commerce", "x".repeat(40));
  }

  private static AcmeMcpProperties mcp() {
    AcmeMcpProperties mcp = mock(AcmeMcpProperties.class);
    when(mcp.emailFrom()).thenReturn("suporte@guardiaofamilia.com.br");
    return mcp;
  }

  @Test
  void renderedNoticeIsFixedTemplateWithOrderAndAmount() throws Exception {
    PaymentNotConfirmedNotifier notifier =
        new PaymentNotConfirmedNotifier(
            mock(EmailDeliveryGateway.class), props(), mcp(), mock(PaymentNoticeRepository.class));

    String html = notifier.render("10005", 15000, "BRL");

    assertThat(html).contains("Reembolso pedido 10005").contains(com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat.format(15000, "BRL"));
    assertThat(html).contains("não houve a confirmação do pagamento");
    assertThat(html).contains("suporte@guardiaofamilia.com.br");
    assertThat(html).doesNotContain("{{");
  }

  @Test
  void sendOnceClaimsThenSendsOnce() throws Exception {
    EmailDeliveryGateway gateway = mock(EmailDeliveryGateway.class);
    PaymentNoticeRepository repo = mock(PaymentNoticeRepository.class);
    UUID email = UUID.randomUUID();
    when(repo.claim(email, "10006")).thenReturn(true);
    when(gateway.deliver(any())).thenReturn(
        new EmailDeliveryResult(
            EmailDeliverySettings.PROVIDER_CLOUDFLARE, "cf-1", null, false, null, List.of(), null));
    PaymentNotConfirmedNotifier notifier = new PaymentNotConfirmedNotifier(gateway, props(), mcp(), repo);

    assertThat(notifier.sendOnce("a@b.com", email, "10006", 3790L, "BRL")).isTrue();
    verify(gateway, times(1)).deliver(any());
  }

  @Test
  void sendOnceWithExistingClaimDoesNotSendAgain() throws Exception {
    EmailDeliveryGateway gateway = mock(EmailDeliveryGateway.class);
    PaymentNoticeRepository repo = mock(PaymentNoticeRepository.class);
    UUID email = UUID.randomUUID();
    when(repo.claim(email, "10006")).thenReturn(false);
    PaymentNotConfirmedNotifier notifier = new PaymentNotConfirmedNotifier(gateway, props(), mcp(), repo);

    assertThat(notifier.sendOnce("a@b.com", email, "10006", 3790L, "BRL")).isFalse();
    verify(gateway, never()).deliver(any());
  }

  @Test
  void failedSendReleasesTheClaimForANewAttempt() throws Exception {
    EmailDeliveryGateway gateway = mock(EmailDeliveryGateway.class);
    PaymentNoticeRepository repo = mock(PaymentNoticeRepository.class);
    UUID email = UUID.randomUUID();
    when(repo.claim(email, "10006")).thenReturn(true);
    when(gateway.deliver(any())).thenThrow(new IllegalStateException("cloudflare fora"));
    PaymentNotConfirmedNotifier notifier = new PaymentNotConfirmedNotifier(gateway, props(), mcp(), repo);

    assertThatThrownBy(() -> notifier.sendOnce("a@b.com", email, "10006", 3790L, "BRL"))
        .isInstanceOf(IllegalStateException.class);
    verify(repo).release(email);
  }

  @Test
  void nullCaseIdentifierNeverClaimsOrSends() throws Exception {
    EmailDeliveryGateway gateway = mock(EmailDeliveryGateway.class);
    PaymentNoticeRepository repo = mock(PaymentNoticeRepository.class);
    PaymentNotConfirmedNotifier notifier = new PaymentNotConfirmedNotifier(gateway, props(), mcp(), repo);

    assertThat(notifier.sendOnce("a@b.com", null, "10006", 3790L, "BRL")).isFalse();
    verify(repo, never()).claim(any(), anyString());
    verify(gateway, never()).deliver(any());
  }
}
