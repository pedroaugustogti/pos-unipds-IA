package com.acme.ecommerce.mcp.refund.service;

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
import com.acme.ecommerce.mcp.payments.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.payments.repository.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.purchase.repository.SalesOrderRepository;
import com.acme.ecommerce.mcp.purchase.service.OrderMcpMapper;
import com.acme.ecommerce.mcp.refund.approval.PaymentNotConfirmedNotifier;
import com.acme.ecommerce.mcp.refund.approval.RefundApprovalService;
import com.acme.ecommerce.mcp.refund.stripe.StripeRefundClient;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Pedido de reembolso sem pagamento capturado (COD ainda não recebido): aviso padrão ao cliente uma vez por caso,
 * sem aprovação, sem refund e sem chamada ao Stripe.
 */
class RefundServiceUnconfirmedPaymentNoticeTest {

  private static final String CLAIMANT = "cliente@exemplo.com";

  private final SalesOrderRepository orders = mock(SalesOrderRepository.class);
  private final PaymentTransactionRepository txs = mock(PaymentTransactionRepository.class);
  private final RefundApprovalService approvals = mock(RefundApprovalService.class);
  private final StripeRefundClient stripe = mock(StripeRefundClient.class);
  private final PaymentNotConfirmedNotifier notifier = mock(PaymentNotConfirmedNotifier.class);
  private final RefundService service;

  RefundServiceUnconfirmedPaymentNoticeTest() {
    SalesOrderEntity order = new SalesOrderEntity();
    order.setId(9);
    order.setUuid(UUID.randomUUID());
    order.setOrderNumber("10006");
    order.setCustomerEmail(CLAIMANT);
    order.setPaymentStatus("cod_pending");
    order.setCurrency("BRL");
    order.setGrandTotal(new BigDecimal("37.90"));
    when(orders.resolveForUpdate(any())).thenReturn(Optional.of(order));
    when(txs.findByOrderIdOrderByIdAsc(any())).thenReturn(List.<PaymentTransactionEntity>of());
    AcmeMcpProperties props = mock(AcmeMcpProperties.class);
    when(props.autoMaxCents()).thenReturn(10000L);
    OrderMcpMapper mapper = mock(OrderMcpMapper.class);
    when(mapper.toTxMap(any())).thenReturn(Map.of());
    service = new RefundService(orders, txs, mapper, props, approvals, stripe, notifier);
  }

  private void request(UUID emailId) {
    assertThatThrownBy(
            () ->
                service.processRefund(
                    "10006", CLAIMANT, 3790L, "BRL", "customer_request", "reembolso", emailId, null))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("cod_pending");
  }

  @Test
  void firstRequestSendsStandardNoticeWithoutApprovalOrRefund() throws Exception {
    UUID email = UUID.randomUUID();

    request(email);

    verify(notifier).sendOnce(eq(CLAIMANT), eq(email), eq("10006"), eq(3790L), eq("BRL"));
    verify(approvals, never()).requestApproval(any(), any(), anyString(), anyString(), anyLong(), anyString(),
        anyString(), any(), any());
    verify(stripe, never()).refund(anyString(), anyLong(), anyString());
  }

  @Test
  void secondRequestForSameCaseDoesNotSendNoticeAgain() throws Exception {
    UUID email = UUID.randomUUID();

    request(email);
    request(email);

    verify(notifier, times(2)).sendOnce(any(), any(), any(), anyLong(), any());
  }

  @Test
  void requestWithoutCaseIdentifierSendsNothing() throws Exception {
    request(null);

    verify(notifier, never()).sendOnce(any(), any(), any(), anyLong(), any());
  }
}
