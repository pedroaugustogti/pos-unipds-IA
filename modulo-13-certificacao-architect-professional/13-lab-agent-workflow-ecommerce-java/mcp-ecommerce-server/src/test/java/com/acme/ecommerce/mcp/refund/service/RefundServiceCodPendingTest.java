package com.acme.ecommerce.mcp.refund.service;

import com.acme.ecommerce.mcp.refund.approval.RefundApprovalService;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.payments.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.payments.repository.PaymentTransactionRepository;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.purchase.repository.SalesOrderRepository;
import com.acme.ecommerce.mcp.purchase.service.OrderMcpMapper;
import com.acme.ecommerce.mcp.support.ToolFailure;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RefundServiceCodPendingTest {

  @Test
  void codPendingRefundIsBlockedEvenWithOfflineAuthorize() {
    SalesOrderEntity order = new SalesOrderEntity();
    order.setId(4);
    order.setCustomerEmail("cliente@exemplo.com");
    order.setPaymentStatus("cod_pending");
    order.setCurrency("BRL");
    order.setGrandTotal(new BigDecimal("37.90"));

    SalesOrderRepository orders = mock(SalesOrderRepository.class);
    PaymentTransactionRepository txs = mock(PaymentTransactionRepository.class);
    OrderMcpMapper mapper = mock(OrderMcpMapper.class);
    AcmeMcpProperties props = mock(AcmeMcpProperties.class);

    // COD "authorize" offline existe desde a compra: sem a guarda explícita, o status mapeado
    // seria "captured" e o reembolso passaria.
    when(orders.resolveForUpdate(any())).thenReturn(Optional.of(order));
    when(txs.findByOrderIdOrderByIdAsc(any())).thenReturn(List.of(new PaymentTransactionEntity()));
    when(mapper.toTxMap(any())).thenReturn(Map.<String, Object>of("action", "authorize"));

    RefundService service =
        new RefundService(
            orders,
            txs,
            mapper,
            props,
            org.mockito.Mockito.mock(RefundApprovalService.class),
            org.mockito.Mockito.mock(com.acme.ecommerce.mcp.refund.stripe.StripeRefundClient.class),
            org.mockito.Mockito.mock(com.acme.ecommerce.mcp.refund.approval.PaymentNotConfirmedNotifier.class));

    assertThatThrownBy(
            () ->
                service.processRefund(
                    "10004", "cliente@exemplo.com", 1800L, "BRL", "reason", "key-1"))
        .isInstanceOf(ToolFailure.class)
        .hasMessageContaining("cod_pending");
  }
}
