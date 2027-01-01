package com.acme.lab.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RejectionEmailTest {

  private static final String DEFAULT_REASON =
      "Sua solicitação de reembolso não atende às condições da nossa política de reembolso.";

  @Test
  void motivoVazioUsaOPadraoDaConfiguracao() {
    assertThat(ApprovalService.normalizeNote(null, DEFAULT_REASON)).isEqualTo(DEFAULT_REASON);
    assertThat(ApprovalService.normalizeNote("   ", DEFAULT_REASON)).isEqualTo(DEFAULT_REASON);
  }

  @Test
  void motivoInformadoPrevaleceSobreOPadrao() {
    assertThat(ApprovalService.normalizeNote("  garrafa intacta  ", DEFAULT_REASON))
        .isEqualTo("garrafa intacta");
  }

  @Test
  void motivoEhLimitadoA500Caracteres() {
    String longo = "x".repeat(800);
    assertThat(ApprovalService.normalizeNote(longo, DEFAULT_REASON)).hasSize(500);
  }

  @Test
  void textoTemPedidoValorEMotivo() {
    String text = RejectionEmail.text("Acme Commerce", "10014", 3500, "BRL", DEFAULT_REASON);
    assertThat(text)
        .contains("pedido 10014")
        .contains("R$ 35,00")
        .contains("não foi aprovada")
        .contains("Motivo: " + DEFAULT_REASON)
        .contains("Equipe Acme Commerce");
  }

  @Test
  void assuntoTemPedidoEmPortugues() {
    assertThat(RejectionEmail.subject("10014"))
        .isEqualTo("Atualização da sua solicitação de reembolso — pedido 10014");
  }

  @Test
  void htmlEscapaMotivoDoAprovador() throws Exception {
    String html =
        RejectionEmail.html("Acme Commerce", "10014", 3500, "BRL", "<script>x</script> & 'aspas' \"duplas\"");
    assertThat(html)
        .doesNotContain("<script>")
        .contains("&lt;script&gt;x&lt;/script&gt; &amp; &#39;aspas&#39; &quot;duplas&quot;");
  }

  @Test
  void htmlUsaOLayoutDeReembolsoEPreencheTodosOsCampos() throws Exception {
    String html = RejectionEmail.html("Acme Commerce", "10014", 3000, "BRL", DEFAULT_REASON);
    assertThat(html)
        .contains("Atualização de reembolso")
        .contains("Acme Commerce · Suporte")
        .contains("<strong>10014</strong>")
        .contains("Não aprovado")
        .contains(">R$ 30,00</td>")
        .contains(">" + DEFAULT_REASON + "</td>")
        .contains("Próximos passos")
        .contains("Acme Commerce · reembolso · 10014")
        .doesNotContain("{{");
  }

  @Test
  void valorFormatadoEmReais() {
    assertThat(RejectionEmail.money(3500, "BRL")).isEqualTo("R$ 35,00");
    assertThat(RejectionEmail.money(12490, "BRL")).isEqualTo("R$ 124,90");
    assertThat(RejectionEmail.money(5, null)).isEqualTo("R$ 0,05");
    assertThat(RejectionEmail.money(1000, "USD")).isEqualTo("USD 10,00");
  }

  @Test
  void jsonDoResultadoTemSoIdsECodigos() {
    assertThat(RejectionNotifier.json("cloudflare", "msg-1", null))
        .isEqualTo("{\"provider\":\"cloudflare\",\"messageId\":\"msg-1\"}");
    assertThat(RejectionNotifier.json(null, null, "sem_destinatario"))
        .isEqualTo("{\"error\":\"sem_destinatario\"}");
    assertThat(RejectionNotifier.json(null, null, null)).isEqualTo("{}");
  }
}
