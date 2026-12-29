package com.acme.ecommerce.mcp.refund.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** O support-refund separa reembolso e resumo do pedido em blocos, sem parágrafo corrido. */
class SupportRefundEmailRenderTest {

  private final SupportRefundEmailHelper helper = new SupportRefundEmailHelper();

  @Test
  void rendersRefundBoxOrderSummaryAndItemsTableSeparately() {
    String html = helper.merge(helper.populate(sampleVars("")));

    assertThat(html)
        .contains(">Reembolso<")
        .contains("Resumo do pedido 10003")
        .contains("Novo (recebido)")
        .contains("Pendente")
        .contains("Aguardando despacho")
        .contains("R$ 124,90")
        .contains("<tr><td>Garrafa &amp; tampa</td></tr>")
        .contains("Recebemos sua solicitação")
        .contains("<p>Aviso</p>")
        .contains("Próximos passos")
        .contains("<ol><li>Revisar</li></ol>")
        .doesNotContain("Analisamos")
        .doesNotContain("Consultamos o pedido")
        .doesNotContain("{{");
  }

  @Test
  void escapesFreeTextSupportMessage() {
    String html = helper.merge(helper.populate(sampleVars("Envie fotos <b>da tampa</b>.")));

    assertThat(html).contains("Envie fotos &lt;b&gt;da tampa&lt;/b&gt;.");
  }

  private static Map<String, Object> sampleVars(String supportMessage) {
    Map<String, Object> vars = new LinkedHashMap<>();
    vars.put("customer_name", "Cliente");
    vars.put("order_number", "10003");
    vars.put("refund_status", "Em análise");
    vars.put("refund_amount", "A definir após análise");
    vars.put("refund_reason", "Produto com defeito");
    vars.put("order_status", "Novo (recebido)");
    vars.put("order_payment_status", "Pendente");
    vars.put("order_shipment_status", "Aguardando despacho");
    vars.put("order_total", "R$ 124,90");
    vars.put("order_items_rows", "<tr><td>Garrafa &amp; tampa</td></tr>");
    vars.put("refund_notice_html", "<p>Aviso</p>");
    vars.put("refund_next_steps_html", "<ol><li>Revisar</li></ol>");
    vars.put("support_message", supportMessage);
    vars.put("store_name", "Acme Commerce");
    vars.put("support_email", "suporte@loja.example");
    return vars;
  }
}
