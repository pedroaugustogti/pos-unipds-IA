package com.acme.lab.refund.approval;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;

/**
 * Texto do e-mail ao cliente quando a solicitação de reembolso é recusada. Função pura: sem banco e sem envio, para
 * ser testada. Texto em PT-BR, como os demais avisos ao cliente; o motivo vem do aprovador e é escapado no HTML.
 */
final class RejectionEmail {

  static final String TEMPLATE_ID = "refund-rejected";
  static final String TEMPLATE_HTML = "templates/email/html/refund-rejected.html";

  private RejectionEmail() {}

  static String subject(String orderNumber) {
    return "Atualização da sua solicitação de reembolso — pedido " + orderNumber;
  }

  static String text(String storeName, String orderNumber, long amountCents, String currency, String reason) {
    return "Olá,\n\n"
        + "Obrigado por nos contar o que aconteceu. Analisamos com atenção sua solicitação de reembolso referente "
        + "ao pedido " + orderNumber + ", no valor de " + money(amountCents, currency)
        + ", e infelizmente ela não foi aprovada desta vez.\n\n"
        + "Motivo: " + reason + "\n\n"
        + "Sentimos muito pelo transtorno. Se você tiver novas informações sobre o pedido, como a data de "
        + "recebimento ou fotos do problema, é só responder este e-mail que nossa equipe analisa com carinho.\n\n"
        + "Um abraço,\nEquipe " + storeName + "\n";
  }

  /**
   * HTML no mesmo layout dos avisos de reembolso da loja ({@code templates/email/html/refund-rejected.html}). Os
   * valores são escapados antes de entrar no template.
   */
  static String html(String storeName, String orderNumber, long amountCents, String currency, String reason)
      throws IOException {
    String template =
        new ClassPathResource(TEMPLATE_HTML).getContentAsString(StandardCharsets.UTF_8);
    return template
        .replace("{{store_name}}", escape(storeName))
        .replace("{{order_number}}", escape(orderNumber))
        .replace("{{amount}}", escape(money(amountCents, currency)))
        .replace("{{reason}}", escape(reason));
  }

  /** Valor em centavos no formato brasileiro (R$ 35,00). Outras moedas mostram o código. */
  static String money(long cents, String currency) {
    String prefix = currency == null || "BRL".equalsIgnoreCase(currency) ? "R$ " : currency + " ";
    long abs = Math.abs(cents);
    return prefix + (cents < 0 ? "-" : "") + (abs / 100) + "," + String.format("%02d", abs % 100);
  }

  static String escape(String s) {
    if (s == null) {
      return "";
    }
    return s.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}
