package com.acme.ecommerce.mcp.refund.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.payments.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.payments.repository.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.purchase.repository.SalesOrderRepository;
import com.acme.ecommerce.mcp.purchase.service.OrderMcpMapper;
import com.acme.ecommerce.mcp.refund.approval.RefundApprovalService;
import com.acme.ecommerce.mcp.refund.stripe.StripeRefundClient;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Reembolso parcial sobre um pedido pago no Stripe: valor enviado ao Stripe, chave por refund, status do pedido
 * e limite do total. Razão em memória: cada refund gravado vira linha que os próximos cálculos leem.
 */
class RefundServicePartialRefundTest {

  private static final String CLAIMANT = "cliente@exemplo.com";
  private static final String PAYMENT_INTENT = "pi_partial_test";

  private final List<PaymentTransactionEntity> ledger = new ArrayList<>();
  private final StripeRefundClient stripe = mock(StripeRefundClient.class);
  private final SalesOrderRepository orders = mock(SalesOrderRepository.class);
  private final SalesOrderEntity order = new SalesOrderEntity();
  private RefundService service;

  @BeforeEach
  void setUp() {
    order.setId(7);
    order.setUuid(UUID.randomUUID());
    order.setOrderNumber("10009");
    order.setCustomerEmail(CLAIMANT);
    order.setPaymentStatus("stripe_captured");
    order.setCurrency("BRL");
    order.setGrandTotal(new BigDecimal("124.90"));

    PaymentTransactionEntity capture = new PaymentTransactionEntity();
    capture.setOrderId(7);
    capture.setUuid(UUID.randomUUID());
    capture.setTransactionId(PAYMENT_INTENT);
    capture.setTransactionType("online");
    capture.setPaymentAction("Automatic");
    capture.setAmount(new BigDecimal("124.90"));
    ledger.add(capture);

    AcmeMcpProperties props = mock(AcmeMcpProperties.class);
    // Limite automático alto só para isolar a mecânica do parcial; o limite de R$ 100 e a aprovação são
    // cobertos em RefundServiceApprovalTest.
    when(props.autoMaxCents()).thenReturn(1_000_000L);
    PaymentTransactionRepository txs = mock(PaymentTransactionRepository.class);
    when(txs.findByOrderIdOrderByIdAsc(any())).thenAnswer(inv -> List.copyOf(ledger));
    when(txs.save(any()))
        .thenAnswer(
            inv -> {
              PaymentTransactionEntity tx = inv.getArgument(0);
              ledger.add(tx);
              return tx;
            });
    OrderMcpMapper mapper = mock(OrderMcpMapper.class);
    when(mapper.toTxMap(any())).thenReturn(Map.of());
    when(orders.resolveForUpdate(any())).thenReturn(Optional.of(order));
    when(stripe.refund(eq(PAYMENT_INTENT), anyLong(), anyString()))
        .thenAnswer(inv -> new StripeRefundClient.Refund("re_" + ledger.size(), "succeeded"));

    service =
        new RefundService(
            orders, txs, mapper, props, mock(RefundApprovalService.class), stripe);
  }

  private void partial(long cents) {
    service.processRefund("10009", CLAIMANT, cents, "BRL", "defect", null);
  }

  @Test
  void partialSendsOnlyTheRequestedAmountToStripeAndMarksPartialStatus() {
    partial(3500L);

    verify(stripe).refund(eq(PAYMENT_INTENT), eq(3500L), anyString());
    assertThat(order.getPaymentStatus()).isEqualTo("partially_refunded");
    assertThat(ledger).hasSize(2);
    assertThat(ledger.get(1).getTransactionType()).isEqualTo("online");
  }

  @Test
  void secondPartialWithSameAmountAndReasonIsNotReplayedFromTheFirst() {
    partial(3500L);
    partial(3500L);

    ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
    verify(stripe, times(2)).refund(eq(PAYMENT_INTENT), eq(3500L), keys.capture());
    assertThat(keys.getAllValues().get(0)).isNotEqualTo(keys.getAllValues().get(1));
    assertThat(ledger).hasSize(3);
    assertThat(order.getPaymentStatus()).isEqualTo("partially_refunded");
  }

  @Test
  void repeatedPartialsCannotExceedTheOrderTotal() {
    partial(12000L);

    assertThatThrownBy(() -> partial(1000L))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("saldo reembolsável excedido");
    verify(stripe, times(1)).refund(anyString(), anyLong(), anyString());
  }

  @Test
  void partialsThatCoverTheTotalMarkTheOrderRefunded() {
    partial(3500L);
    partial(3500L);
    partial(3500L);
    partial(12490L - 10500L);

    assertThat(order.getPaymentStatus()).isEqualTo("refunded");
  }

  @Test
  void nonPositiveAmountIsRejectedBeforeAnyStripeCall() {
    assertThatThrownBy(() -> partial(0L))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("maior que zero");
    verify(stripe, times(0)).refund(anyString(), anyLong(), anyString());
  }
}
