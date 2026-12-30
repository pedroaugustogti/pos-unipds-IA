package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.purchase.repository.OrderItemRepository;
import com.acme.lab.inbox.approval.ApprovalTokens;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Regras de envio da aprovação: fechado sem segredo, um token por destinatário, sem reenvio. */
class RefundApprovalServiceTest {

  private static final String SECRET = UUID.randomUUID() + UUID.randomUUID().toString();
  private static final String BASE = "https://aprovacao.guardiaofamilia.com.br";

  private static SalesOrderEntity order() {
    SalesOrderEntity o = new SalesOrderEntity();
    o.setId(7);
    o.setOrderNumber("10005");
    o.setCustomerEmail("cliente@example.com");
    o.setCurrency("BRL");
    o.setGrandTotal(new BigDecimal("200.00"));
    o.setPaymentStatus("paid");
    o.setStatus("new");
    o.setShipmentStatus("pending");
    return o;
  }

  private record Fixture(
      RefundApprovalService service,
      RefundApprovalRepository repo,
      RefundApprovalNotifier notifier) {}

  private static Fixture fixture(String secret, List<String> recipients) throws Exception {
    RefundApprovalRepository repo = mock(RefundApprovalRepository.class);
    RefundApprovalNotifier notifier = mock(RefundApprovalNotifier.class);
    OrderItemRepository items = mock(OrderItemRepository.class);
    RefundApprovalSummaryBuilder builder = mock(RefundApprovalSummaryBuilder.class);
    RefundApprovalProperties props =
        new RefundApprovalProperties(recipients, BASE, "Acme Commerce", secret);
    when(repo.findOpen(anyString())).thenReturn(Optional.empty());
    when(items.findByOrderIdOrderByIdAsc(any())).thenReturn(List.of());
    when(builder.build(any(), any(), any(), any(), anyLong(), anyString(), anyString(), any(), anyString(), any()))
        .thenReturn(new RefundApprovalSummary("10005", "R$ 200,00", "Novo", "Pago", "Aguardando envio",
            "R$ 150,00", "BRL", "defect", null, "c***@example.com", "30/12/2026 10:00",
            List.of(), List.of(), List.of()));
    when(notifier.confirmationUrl(any(), anyString(), anyString())).thenReturn(BASE + "/approvals/x?a=y&r=z");
    when(notifier.send(any(), any(), anyString(), anyString())).thenReturn("cf-1");
    RefundApprovalService service =
        new RefundApprovalService(repo, notifier, props, builder, items, JsonMapper.builder().build());
    return new Fixture(service, repo, notifier);
  }

  private static long anyLong() {
    return org.mockito.ArgumentMatchers.anyLong();
  }

  @Test
  void withoutTokenSecretNothingIsCreatedOrSent() throws Exception {
    Fixture f = fixture("", List.of("aprovador@example.com"));

    RefundApprovalService.Outcome out =
        f.service().requestApproval(order(), List.of(), "10005", "cliente@example.com", 15000, "BRL", "defect");

    assertThat(out.notified()).isFalse();
    assertThat(out.detail()).contains("ACME_APPROVAL_TOKEN_SECRET");
    verify(f.repo(), never()).insertRequest(any(), anyString(), anyString(), anyString(), anyLong(), anyString(), anyString(), any(), any(), anyString(), anyString());
    verify(f.notifier(), never()).send(any(), any(), anyString(), anyString());
  }

  @Test
  void oneTokenPerRecipientIsBoundAndOnlyHashesAreStored() throws Exception {
    Fixture f = fixture(SECRET, List.of("aprovador@example.com", "outro@example.com"));

    RefundApprovalService.Outcome out =
        f.service().requestApproval(order(), List.of(), "10005", "cliente@example.com", 15000, "BRL", "defect");

    assertThat(out.notified()).isTrue();
    verify(f.repo(), org.mockito.Mockito.times(4))
        .insertToken(any(), any(), anyString(), anyString(), anyString());
    verify(f.repo()).markNotified(any());
    // Hash do token gravado: o token em texto nunca vai ao banco.
    org.mockito.ArgumentCaptor<String> hashes = org.mockito.ArgumentCaptor.forClass(String.class);
    verify(f.repo(), org.mockito.Mockito.times(4))
        .insertToken(any(), any(), anyString(), anyString(), hashes.capture());
    assertThat(hashes.getAllValues()).hasSize(4).allMatch(h -> h.length() == 64);
  }

  @Test
  void alreadyNotifiedRequestIsNotResent() throws Exception {
    Fixture f = fixture(SECRET, List.of("aprovador@example.com"));
    UUID existing = UUID.randomUUID();
    when(f.repo().findOpen(anyString()))
        .thenReturn(Optional.of(new RefundApprovalRepository.Active(existing, "NOTIFIED")));

    RefundApprovalService.Outcome out =
        f.service().requestApproval(order(), List.of(), "10005", "cliente@example.com", 15000, "BRL", "defect");

    assertThat(out.notified()).isTrue();
    assertThat(out.requestId()).isEqualTo(existing);
    verify(f.notifier(), never()).send(any(), any(), anyString(), anyString());
  }

  @Test
  void localPublicUrlIsRefusedBeforeAnythingIsStored() throws Exception {
    RefundApprovalRepository repo = mock(RefundApprovalRepository.class);
    RefundApprovalNotifier notifier = mock(RefundApprovalNotifier.class);
    RefundApprovalProperties props =
        new RefundApprovalProperties(List.of("a@example.com"), "http://localhost:8095", "Acme", SECRET);
    RefundApprovalService service = new RefundApprovalService(
        repo, notifier, props, mock(RefundApprovalSummaryBuilder.class), mock(OrderItemRepository.class),
        JsonMapper.builder().build());

    RefundApprovalService.Outcome out =
        service.requestApproval(order(), List.of(), "10005", "cliente@example.com", 15000, "BRL", "defect");

    assertThat(out.notified()).isFalse();
    assertThat(out.detail()).contains("localhost");
    verify(repo, never()).insertRequest(any(), anyString(), anyString(), anyString(), anyLong(), anyString(), anyString(), any(), any(), anyString(), anyString());
  }

  @Test
  void consumeUsesTheSameArgumentHashAsTheApproval() {
    RefundApprovalRepository repo = mock(RefundApprovalRepository.class);
    when(repo.consumeApproved(anyString())).thenReturn(true);
    RefundApprovalService service = new RefundApprovalService(
        repo, mock(RefundApprovalNotifier.class),
        new RefundApprovalProperties(List.of(), BASE, "Acme", SECRET),
        mock(RefundApprovalSummaryBuilder.class), mock(OrderItemRepository.class), JsonMapper.builder().build());

    assertThat(service.consumeApproval("10005", "cliente@example.com", 15000, "BRL", "defect")).isTrue();
    verify(repo).consumeApproved(ApprovalTokens.argsHash("10005", "cliente@example.com", 15000, "BRL", "defect"));
  }
}
