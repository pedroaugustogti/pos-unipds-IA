package com.acme.ecommerce.mcp.refund.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.payments.repository.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.purchase.repository.SalesOrderRepository;
import com.acme.ecommerce.mcp.purchase.service.OrderMcpMapper;
import com.acme.ecommerce.mcp.refund.approval.RefundApprovalService;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reembolso acima do limite: sem aprovação abre pedido; com aprovação consumível, não bloqueia. */
class RefundServiceApprovalTest {

  private static final String CLAIMANT = "cliente@exemplo.com";

  private static SalesOrderEntity paidOrder() {
    SalesOrderEntity order = new SalesOrderEntity();
    order.setId(7);
    order.setCustomerEmail(CLAIMANT);
    order.setPaymentStatus("paid");
    order.setCurrency("BRL");
    order.setGrandTotal(new BigDecimal("200.00"));
    return order;
  }

  private static RefundService service(
      SalesOrderRepository orders, RefundApprovalService approvals) {
    AcmeMcpProperties props = mock(AcmeMcpProperties.class);
    when(props.autoMaxCents()).thenReturn(10000L);
    PaymentTransactionRepository txs = mock(PaymentTransactionRepository.class);
    when(txs.findByOrderIdOrderByIdAsc(any())).thenReturn(List.of());
    return new RefundService(
        orders,
        txs,
        mock(OrderMcpMapper.class),
        props,
        approvals,
        mock(com.acme.ecommerce.mcp.refund.stripe.StripeRefundClient.class),
        mock(com.acme.ecommerce.mcp.refund.approval.PaymentNotConfirmedNotifier.class));
  }

  @Test
  void aboveLimitWithoutApprovalOpensRequestAndBlocks() {
    SalesOrderRepository orders = mock(SalesOrderRepository.class);
    when(orders.resolveForUpdate(any())).thenReturn(Optional.of(paidOrder()));
    RefundApprovalService approvals = mock(RefundApprovalService.class);
    UUID requestId = UUID.fromString("22222222-2222-2222-2222-222222222222");
    when(approvals.consumeApproval(anyString(), anyString(), anyLong(), anyString(), anyString()))
        .thenReturn(false);
    when(approvals.requestApproval(any(), any(), anyString(), anyString(), anyLong(), anyString(), anyString(), any(), any()))
        .thenReturn(new RefundApprovalService.Outcome(requestId, true, "e-mail de aprovação enviado"));

    assertThatThrownBy(
            () -> service(orders, approvals).processRefund("10005", CLAIMANT, 15000L, "BRL", "defect", null))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("hitl_required")
        .hasMessageContaining("approval_request_id=" + requestId);

    verify(approvals).requestApproval(any(), any(), eq("10005"), eq(CLAIMANT), eq(15000L), eq("BRL"), eq("defect"), any(), any());
  }

  @Test
  void aboveLimitWithConsumableApprovalDoesNotBlock() {
    SalesOrderRepository orders = mock(SalesOrderRepository.class);
    when(orders.resolveForUpdate(any())).thenReturn(Optional.of(paidOrder()));
    RefundApprovalService approvals = mock(RefundApprovalService.class);
    when(approvals.consumeApproval(anyString(), anyString(), anyLong(), anyString(), anyString()))
        .thenReturn(true);

    // Depois da checagem a execução segue para a gravação, que o mock não completa: o teste só
    // exige que o bloqueio por hitl não aconteça.
    Throwable thrown = catchThrowable(
        () -> service(orders, approvals).processRefund("10005", CLAIMANT, 15000L, "BRL", "defect", null));

    assertThat(thrown == null || !String.valueOf(thrown.getMessage()).contains("hitl_required")).isTrue();
    verify(approvals).consumeApproval("10005", CLAIMANT, 15000L, "BRL", "defect");
  }
}
