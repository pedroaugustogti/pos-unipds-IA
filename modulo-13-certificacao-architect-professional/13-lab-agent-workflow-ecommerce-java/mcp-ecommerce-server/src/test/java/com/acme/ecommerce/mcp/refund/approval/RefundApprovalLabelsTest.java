package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RefundApprovalLabelsTest {

  @Test
  void normalizesOrderPaymentAndShipmentCodes() {
    assertThat(RefundApprovalLabels.orderStatus("processing")).isEqualTo("Em processamento");
    assertThat(RefundApprovalLabels.paymentStatus("stripe_captured")).isEqualTo("Pago (Stripe)");
    assertThat(RefundApprovalLabels.shipmentStatus("pending")).isEqualTo("Aguardando envio");
  }

  @Test
  void unknownCodeIsKeptAndEmptyBecomesDash() {
    assertThat(RefundApprovalLabels.paymentStatus("codigo_novo")).isEqualTo("codigo_novo");
    assertThat(RefundApprovalLabels.orderStatus(null)).isEqualTo("—");
    assertThat(RefundApprovalLabels.orderStatus("  ")).isEqualTo("—");
  }

  @Test
  void reasonTextUsesCustomerSummaryWithCodeLabel() {
    assertThat(RefundApprovalLabels.reasonText("Vaso chegou trincado", "defect"))
        .isEqualTo("Vaso chegou trincado (Produto com defeito)");
  }

  @Test
  void reasonTextWithoutSummaryFallsBackToLabel() {
    assertThat(RefundApprovalLabels.reasonText(null, "customer_request")).isEqualTo("Solicitação do cliente");
    assertThat(RefundApprovalLabels.reasonText("  ", "customer_request")).isEqualTo("Solicitação do cliente");
  }
}
