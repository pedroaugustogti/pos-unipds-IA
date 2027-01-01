package com.acme.lab.refund.approval;

import com.acme.lab.refund.approval.ApprovalRepository.RequestRow;
import com.acme.lab.refund.approval.ApprovalService.Outcome;
import com.acme.lab.refund.approval.ApprovalService.Review;
import java.util.UUID;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Páginas HTML da decisão. A confirmação mostra o resumo (o mesmo gravado na solicitação e enviado no e-mail)
 * e dois formulários POST, aprovar e recusar, cada um com alerta de confirmação do navegador. Consultar a página
 * não muda estado. Todo valor vindo do banco é escapado.
 */
final class ApprovalPages {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private ApprovalPages() {}

  static String confirm(UUID id, String approveToken, String rejectToken, Review review, String storeName) {
    RequestRow req = review.request();
    JsonNode s = JSON.readTree(req.summaryJson());
    StringBuilder body = new StringBuilder();
    body.append(section("Solicitação"))
        .append(table(
            row("Pedido", text(s, "orderNumber")),
            row("Valor solicitado", text(s, "requestedAmount")),
            row("Motivo", reasonText(s)),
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

    String pedido = text(s, "orderNumber");
    String valor = text(s, "requestedAmount");
    StringBuilder actions = new StringBuilder();
    if (review.canApprove()) {
      actions.append(form(id, "approve", approveToken, "Aprovar reembolso", "btn-approve",
          "Aprovar o reembolso de " + valor + " do pedido " + pedido + "? A aprovação só vale para uma execução do reembolso."));
    }
    if (review.canReject()) {
      actions.append(rejectForm(id, rejectToken, pedido, valor));
    }
    if (actions.length() > 0) {
      body.append("<div class=\"actions\">").append(actions).append("</div>");
    }
    // Mensagens do que não pode ser feito agora (token usado, solicitação decidida, pagamento não capturado, etc.).
    if (!review.canApprove()) {
      body.append("<p class=\"warn\">").append(approveNote(review)).append("</p>");
    }
    if (!review.canReject() && review.reject() != Outcome.OK) {
      body.append("<p class=\"warn\">").append(message(review.reject())).append("</p>");
    }
    return page(storeName, "Decidir reembolso", body.toString());
  }

  static String result(Outcome outcome, String storeName) {
    boolean good = outcome == Outcome.APPROVED || outcome == Outcome.REJECTED;
    String title =
        switch (outcome) {
          case APPROVED -> "Reembolso aprovado";
          case REJECTED -> "Reembolso recusado";
          default -> "Não foi possível registrar a decisão";
        };
    return page(storeName, title, "<p class=\"" + (good ? "ok" : "warn") + "\">" + message(outcome) + "</p>");
  }

  static String notFound(String storeName) {
    return page(storeName, "Link inválido", "<p class=\"warn\">" + message(Outcome.INVALID) + "</p>");
  }

  static String message(Outcome outcome) {
    return switch (outcome) {
      case OK -> "Solicitação aberta.";
      case APPROVED -> "Aprovado. A aprovação fica registrada e vale para uma única execução do reembolso.";
      case REJECTED -> "Recusado. A solicitação fica encerrada e o reembolso não é executado.";
      case INVALID -> "Link inválido. Peça um novo e-mail de aprovação.";
      case ALREADY_USED -> "Este link já foi usado.";
      case NOT_PENDING -> "Esta solicitação não está mais pendente de decisão.";
      case PAYMENT_NOT_CAPTURED -> "Não é possível aprovar: o pagamento do pedido não está capturado no sistema.";
    };
  }

  private static String approveNote(Review review) {
    if (review.approve() == Outcome.OK) {
      // Token de aprovar válido, mas o pagamento não está capturado.
      return message(Outcome.PAYMENT_NOT_CAPTURED);
    }
    return message(review.approve());
  }

  /** Recusa com campo de motivo opcional. O alerta de confirmação continua no botão. */
  private static String rejectForm(UUID id, String token, String pedido, String valor) {
    return "<form method=\"post\" action=\"/approvals/" + id + "/reject\" "
        + "onsubmit=\"" + esc("return confirm('" + jsEscape("Recusar o reembolso de " + valor + " do pedido " + pedido + "? A recusa encerra esta solicitação.") + "');") + "\">"
        + "<input type=\"hidden\" name=\"t\" value=\"" + esc(token) + "\">"
        + "<label style=\"display:block;font-size:13px;color:#374151;margin-bottom:4px\">Motivo da recusa (opcional)</label>"
        + "<textarea name=\"motivo\" maxlength=\"500\" rows=\"3\" style=\"width:100%;box-sizing:border-box;font:inherit;padding:8px\"></textarea>"
        + "<button type=\"submit\" class=\"btn-reject\">Recusar reembolso</button></form>";
  }

  private static String form(UUID id, String action, String token, String label, String cssClass, String confirmText) {
    return "<form method=\"post\" action=\"/approvals/" + id + "/" + action + "\" "
        + "onsubmit=\"" + esc("return confirm('" + jsEscape(confirmText) + "');") + "\">"
        + "<input type=\"hidden\" name=\"t\" value=\"" + esc(token) + "\">"
        + "<button type=\"submit\" class=\"" + cssClass + "\">" + esc(label) + "</button></form>";
  }

  private static String page(String storeName, String title, String body) {
    return """
        <!DOCTYPE html>
        <html lang="pt-BR"><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>%s</title>
        <style>
          *{box-sizing:border-box}
          body{margin:0;padding:24px;background:#f3f4f6;font-family:Segoe UI,Roboto,Helvetica,Arial,sans-serif;color:#111827;font-size:16px;line-height:1.5;-webkit-text-size-adjust:100%%}
          main{max-width:560px;margin:0 auto;background:#fff;border:1px solid #e5e7eb;border-radius:8px;padding:24px;overflow-wrap:anywhere}
          h1{font-size:22px;line-height:1.25;margin:0 0 4px;color:#9f1239}
          h2{font-size:13px;text-transform:uppercase;letter-spacing:.06em;color:#374151;margin:20px 0 8px}
          table{width:100%%;border-collapse:collapse;font-size:15px}
          td,th{padding:8px 10px;border-bottom:1px solid #e5e7eb;text-align:left;vertical-align:top}
          td.k{color:#6b7280;width:40%%}
          .ok{color:#166534}.warn{color:#9f1239}
          .actions{display:flex;gap:12px;margin-top:20px}
          .actions form{margin:0;flex:1}
          textarea{font-size:16px}
          button{width:100%%;min-height:48px;padding:12px 18px;color:#fff;border:0;border-radius:6px;font-size:16px;font-weight:600;cursor:pointer}
          .btn-approve{background:#166534}.btn-reject{background:#b3261e}
          button:focus-visible,textarea:focus-visible{outline:3px solid #fb7185;outline-offset:2px}
          @media (max-width:600px){
            body{padding:12px}
            main{padding:18px 16px;border-radius:0;border-left:0;border-right:0}
            h1{font-size:20px}
            table{font-size:15px}
            tr{display:block;border-bottom:1px solid #e5e7eb;padding:6px 0}
            td,th{display:block;width:100%%;border:0;padding:4px 0}
            td.k{width:100%%;font-size:13px;padding-bottom:0}
            .actions{flex-direction:column;gap:14px}
          }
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

  /** Resumo do motivo do cliente (do e-mail) com o código entre parênteses; sem resumo, só o código. */
  private static String reasonText(JsonNode node) {
    String summary = node.path("reasonSummary").asText("");
    String code = text(node, "reasonId");
    return summary.isBlank() ? code : summary.strip() + " (" + code + ")";
  }

  private static String esc(String s) {
    return HtmlUtils.htmlEscape(s == null ? "" : s);
  }

  /** Texto dentro de aspas simples de um atributo JS: escapa aspas e barras. */
  private static String jsEscape(String s) {
    return s.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"").replace("\n", " ");
  }
}
