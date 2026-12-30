package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.ecommerce.mcp.EcommerceMcpApplication;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Envio REAL do pedido de aprovação (Cloudflare) só para acme.refund-approval.recipients. Exige
 * {@code -Dacme.live.approval-email=true} e as variáveis ACME_APPROVAL_TOKEN_SECRET e
 * ACME_APPROVAL_PUBLIC_BASE_URL definidas pelo dono do PC. Pedido fictício: aprovar não libera nada.
 */
@SpringBootTest(classes = EcommerceMcpApplication.class)
@EnabledIfSystemProperty(named = "acme.live.approval-email", matches = "true")
class RefundApprovalLiveSendTest {

  @Autowired private RefundApprovalService service;

  @Test
  void sendsApprovalEmailToConfiguredRecipients() {
    SalesOrderEntity order = new SalesOrderEntity();
    order.setId(-1);
    order.setOrderNumber("ORD-TESTE-APROVACAO-" + System.currentTimeMillis());
    order.setCustomerEmail("cliente-teste@example.invalid");
    order.setCurrency("BRL");
    order.setGrandTotal(new BigDecimal("200.00"));
    order.setPaymentStatus("paid");
    order.setStatus("new");
    order.setShipmentStatus("pending");

    RefundApprovalService.Outcome outcome =
        service.requestApproval(
            order, List.of(), order.getOrderNumber(), "cliente-teste@example.invalid", 15000, "BRL", "teste-envio-real");
    System.out.println("LIVE_APPROVAL requestId=" + outcome.requestId() + " notified=" + outcome.notified()
        + " detail=" + outcome.detail());
    assertThat(outcome.notified()).as(outcome.detail()).isTrue();
  }
}
