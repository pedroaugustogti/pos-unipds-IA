package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.lab.email.delivery.EmailDeliveryGateway;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Aviso padrão de pagamento não confirmado: template fixo, sem geração por modelo, sem placeholder sobrando. */
class PaymentNotConfirmedNotifierTest {

  @Test
  void renderedNoticeIsFixedTemplateWithOrderAndAmount() throws Exception {
    AcmeMcpProperties mcp = mock(AcmeMcpProperties.class);
    when(mcp.emailFrom()).thenReturn("suporte@guardiaofamilia.com.br");
    RefundApprovalProperties props =
        new RefundApprovalProperties(List.of(), "https://aprovacao.guardiaofamilia.com.br", "Acme Commerce", "x".repeat(40));
    PaymentNotConfirmedNotifier notifier =
        new PaymentNotConfirmedNotifier(mock(EmailDeliveryGateway.class), props, mcp);

    String html = notifier.render("10005", 15000, "BRL");

    assertThat(html).contains("Reembolso pedido 10005").contains(com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat.format(15000, "BRL"));
    assertThat(html).contains("não houve a confirmação do pagamento");
    assertThat(html).contains("suporte@guardiaofamilia.com.br");
    assertThat(html).doesNotContain("{{");
  }
}
