package com.acme.lab.refund.approval;

import com.acme.lab.refund.approval.ApprovalRepository.RequestRow;
import com.acme.lab.refund.approval.ApprovalService.Outcome;
import java.util.UUID;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Páginas HTML da aprovação. A confirmação mostra o resumo (o mesmo gravado na solicitação e enviado no
 * e-mail) e um formulário POST com o token. Todo valor vindo do banco é escapado.
 */
final class ApprovalPages {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private ApprovalPages() {}

  static String confirm(UUID id, String token, ApprovalService.Review review, String storeName) {
    RequestRow req = review.request();
    JsonNode s = JSON.readTree(req.summaryJson());
    StringBuilder body = new StringBuilder();
    body.append(section("Solicitação"))
        .append(table(
            row("Pedido", text(s, "orderNumber")),
            row("Valor solicitado", text(s, "requestedAmount")),
            row("Motivo", text(s, "reasonId")),
            row("Cliente", text(s, "claimantMasked")),
            row("Recebido em", text(s, "requestedAt"))));
    body.append(section("Resumo do pedido"))
        .append(table(
            row("Status do pedido", text(s, "orderStatus")),
            row("Pagamento (na solicitação)", text(s, "paymentStatus")),
            row("Envio", text(s, "shipmentStatus")),
            row("Valor total", text(s, "orderTotal"))));
    body.append(itemsTable(s.path("items")));
    body.append(section("Reembolsos já feitos neste pedido"))
        .append(simpleTable(s.path("refunds"), new String[] {"at", "amount"}));
    body.append(section("Histórico de solicitações"))
        .append(historyTable(s.path("history")));

    String paymentNow = review.paymentStatus() == null ? "pedido não encontrado" : review.paymentStatus();
    body.append(section("Situação agora"))
        .append("<p>Pagamento no sistema agora: <strong>").append(esc(paymentNow)).append("</strong></p>");

    if (review.canApprove()) {
      body.append("<form method=\"post\" action=\"/approvals/").append(id).append("/approve\">")
          .append("<input type=\"hidden\" name=\"t\" value=\"").append(esc(token)).append("\">")
          .append("<p>Ao confirmar, você aprova este reembolso de <strong>")
          .append(esc(text(s, "requestedAmount"))).append("</strong> do pedido <strong>")
          .append(esc(text(s, "orderNumber"))).append("</strong>.</p>")
          .append("<button type=\"submit\">Confirmar aprovação</button></form>");
    } else {
      body.append("<p class=\"warn\">").append(message(review.outcome())).append("</p>");
    }
    return page(storeName, "Aprovar reembolso", body.toString());
  }

  static String result(Outcome outcome, String storeName) {
    String title = outcome == Outcome.APPROVED ? "Reembolso aprovado" : "Não foi possível aprovar";
    return page(storeName, title, "<p class=\"" + (outcome == Outcome.APPROVED ? "ok" : "warn") + "\">"
        + message(outcome) + "</p>");
  }

  static String notFound(String storeName) {
    return page(storeName, "Link inválido", "<p class=\"warn\">" + message(Outcome.INVALID) + "</p>");
  }

  static String message(Outcome outcome) {
    return switch (outcome) {
      case OK -> "Solicitação aberta.";
      case APPROVED -> "Aprovado. A aprovação fica registrada e vale para uma única execução do reembolso.";
      case INVALID -> "Link inválido. Peça um novo e-mail de aprovação.";
      case ALREADY_USED -> "Este link já foi usado.";
      case NOT_PENDING -> "Esta solicitação não está mais pendente de aprovação.";
      case PAYMENT_NOT_CAPTURED -> "Não é possível aprovar: o pagamento do pedido não está capturado no sistema.";
    };
  }

  private static String page(String storeName, String title, String body) {
    return """
        <!DOCTYPE html>
        <html lang="pt-BR"><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>%s</title>
        <style>
          body{margin:0;padding:24px;background:#f3f4f6;font-family:Segoe UI,Roboto,Helvetica,Arial,sans-serif;color:#111827}
          main{max-width:560px;margin:0 auto;background:#fff;border:1px solid #e5e7eb;padding:24px}
          h1{font-size:20px;margin:0 0 4px;color:#9f1239}
          h2{font-size:13px;text-transform:uppercase;letter-spacing:.06em;color:#374151;margin:20px 0 8px}
          table{width:100%%;border-collapse:collapse;font-size:14px}
          td,th{padding:8px 10px;border-bottom:1px solid #e5e7eb;text-align:left;vertical-align:top}
          td.k{color:#6b7280;width:40%%}
          .ok{color:#166534}.warn{color:#9f1239}
          button{margin-top:16px;padding:14px 22px;background:#9f1239;color:#fff;border:0;border-radius:6px;font-size:16px;cursor:pointer}
        </style></head>
        <body><main>
        <div style="font-size:12px;color:#6b7280">%s · aprovação interna</div>
        <h1>%s</h1>
        %s
        </main></body></html>
        """
        .formatted(esc(title), esc(storeName), esc(title), body);
  }

  private static String section(String title) {
    return "<h2>" + esc(title) + "</h2>";
  }

  private static String table(String... rows) {
    return "<table>" + String.join("", rows) + "</table>";
  }

  private static String row(String k, String v) {
    return "<tr><td class=\"k\">" + esc(k) + "</td><td>" + esc(v) + "</td></tr>";
  }

  private static String itemsTable(JsonNode items) {
    StringBuilder sb = new StringBuilder("<h2>Itens</h2><table>");
    for (JsonNode i : items) {
      sb.append("<tr><td>").append(esc(i.path("name").asText()))
          .append(" × ").append(i.path("qty").asInt())
          .append("</td><td style=\"text-align:right\">").append(esc(i.path("lineTotal").asText()))
          .append("</td></tr>");
    }
    return sb.append("</table>").toString();
  }

  private static String simpleTable(JsonNode rows, String[] cols) {
    if (rows.isEmpty()) {
      return "<p>Nenhum.</p>";
    }
    StringBuilder sb = new StringBuilder("<table>");
    for (JsonNode r : rows) {
      sb.append("<tr>");
      for (String c : cols) {
        sb.append("<td>").append(esc(r.path(c).asText())).append("</td>");
      }
      sb.append("</tr>");
    }
    return sb.append("</table>").toString();
  }

  private static String historyTable(JsonNode rows) {
    if (rows.isEmpty()) {
      return "<p>Sem solicitações anteriores para este pedido.</p>";
    }
    StringBuilder sb = new StringBuilder("<table>");
    for (JsonNode r : rows) {
      sb.append("<tr><td>").append(esc(r.path("at").asText()))
          .append("</td><td>").append(esc(r.path("status").asText()))
          .append(" · ").append(esc(r.path("decidedBy").asText()))
          .append("</td><td style=\"text-align:right\">").append(esc(r.path("amount").asText()))
          .append("</td></tr>");
    }
    return sb.append("</table>").toString();
  }

  private static String text(JsonNode node, String field) {
    return node.path(field).asText("—");
  }

  private static String esc(String s) {
    return HtmlUtils.htmlEscape(s == null ? "" : s);
  }
}
