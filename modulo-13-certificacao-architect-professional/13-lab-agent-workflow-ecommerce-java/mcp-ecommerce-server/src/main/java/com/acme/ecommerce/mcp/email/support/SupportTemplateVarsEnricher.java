package com.acme.ecommerce.mcp.email.support;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.domain.EvershopOrderService;
import com.acme.ecommerce.mcp.domain.EvershopOrderService.ToolFailure;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import com.acme.ecommerce.mcp.support.OrderOwnership;
import com.acme.ecommerce.mcp.support.OrderOwnership.OwnershipResult;
import java.text.NumberFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Preenche template_vars de support-* com dados de lookup_order / verify_payment. */
@Component
public class SupportTemplateVarsEnricher {

  private final EvershopOrderService orders;
  private final AcmeMcpProperties properties;

  public SupportTemplateVarsEnricher(EvershopOrderService orders, AcmeMcpProperties properties) {
    this.orders = orders;
    this.properties = properties;
  }

  public Map<String, Object> enrich(String template, Map<String, Object> vars, String recipientEmail) {
    if (template == null || !EmailSendConstants.SUPPORT_REPLY_TEMPLATES.contains(template)) {
      return vars;
    }
    String orderRef = text(vars.get("order_number"));
    if (orderRef == null) {
      return vars;
    }
    Optional<Map<String, Object>> orderOpt = orders.findOrder(orderRef);
    if (orderOpt.isEmpty()) {
      return vars;
    }
    Map<String, Object> order = orderOpt.get();
    String claim = recipientEmail != null ? recipientEmail.trim() : "";
    if (!claim.isEmpty()) {
      OwnershipResult ownership =
          OrderOwnership.assertOrderClaimant((String) order.get("customer_email"), claim);
      if (!ownership.ok()) {
        return vars;
      }
    }

    Map<String, Object> out = new HashMap<>(vars);
    putIfBlank(out, "customer_name", firstName((String) order.get("customer_full_name")));
    putIfBlank(out, "customer_email", order.get("customer_email"));
    putIfBlank(out, "order_number", order.get("order_number"));

    switch (template) {
      case "support-delivery" -> enrichDelivery(out, order);
      case "support-payment" -> enrichPayment(out, order, orderRef, claim);
      case "support-refund" -> enrichRefund(out, order);
      default -> {}
    }
    return out;
  }

  private void enrichDelivery(Map<String, Object> vars, Map<String, Object> order) {
    String rawShipment = text(order.get("shipment_status"));
    putIfBlank(vars, "shipment_status", humanizeShipment(rawShipment));
    putIfBlank(vars, "sla_days", String.valueOf(properties.deliverySlaDays()));
    putIfBlank(vars, "tracking_code", "Ainda não disponível");
    putIfBlank(vars, "assessment", deliveryAssessment(rawShipment, properties.deliverySlaDays()));
    enrichOrderSummaryTable(vars, order);
  }

  private static void enrichOrderSummaryTable(Map<String, Object> vars, Map<String, Object> order) {
    putIfBlank(vars, "order_status", humanizeOrderStatus(text(order.get("status"))));
    putIfBlank(vars, "order_payment_status", humanizePayment(text(order.get("payment_status"))));
    putIfBlank(
        vars,
        "order_total",
        formatMoney(order.get("total_cents"), String.valueOf(order.get("currency"))));
    putIfBlank(vars, "order_items_rows", buildOrderItemsRowsHtml(order));
  }

  private void enrichPayment(
      Map<String, Object> vars, Map<String, Object> order, String orderRef, String claimantEmail) {
    try {
      if (!claimantEmail.isBlank()) {
        Map<String, Object> payment = orders.verifyPayment(orderRef, claimantEmail);
        putIfBlank(vars, "payment_status", humanizePayment((String) payment.get("status")));
        putIfBlank(
            vars,
            "payment_amount",
            formatMoney(payment.get("amount_cents"), String.valueOf(payment.get("currency"))));
        putIfBlank(vars, "payment_transaction_id", text(payment.get("transaction_id")));
        putIfBlank(
            vars,
            "payment_method",
            text(order.get("payment_method_name")) != null
                ? text(order.get("payment_method_name"))
                : text(order.get("payment_method")));
      } else {
        putIfBlank(vars, "payment_status", humanizePayment(text(order.get("payment_status"))));
        putIfBlank(
            vars,
            "payment_amount",
            formatMoney(order.get("total_cents"), String.valueOf(order.get("currency"))));
      }
    } catch (ToolFailure ignored) {
      putIfBlank(vars, "payment_status", humanizePayment(text(order.get("payment_status"))));
      putIfBlank(
          vars,
          "payment_amount",
          formatMoney(order.get("total_cents"), String.valueOf(order.get("currency"))));
    }
    putIfBlank(vars, "support_message", defaultOrderContext(order));
  }

  @SuppressWarnings("unchecked")
  private void enrichRefund(Map<String, Object> vars, Map<String, Object> order) {
    String payStatus = text(order.get("payment_status"));
    putIfBlank(vars, "refund_status", humanizeRefundStatus(payStatus));
    long refundedCents = sumRefundCents((List<Map<String, Object>>) order.get("transactions"));
    if (refundedCents > 0) {
      putIfBlank(
          vars,
          "refund_amount",
          formatMoney(refundedCents, String.valueOf(order.get("currency"))));
    } else {
      putIfBlank(
          vars,
          "refund_amount",
          formatMoney(order.get("total_cents"), String.valueOf(order.get("currency"))));
    }
    putIfBlank(vars, "refund_reason", "Consulta de suporte sobre reembolso");
    putIfBlank(vars, "support_message", defaultOrderContext(order));
  }

  private static long sumRefundCents(List<Map<String, Object>> txs) {
    if (txs == null) {
      return 0L;
    }
    return txs.stream()
        .filter(t -> "refund".equalsIgnoreCase(String.valueOf(t.get("action"))))
        .mapToLong(t -> MoneyUtils.toCents(t.get("amount_cents")))
        .sum();
  }

  private static String defaultOrderContext(Map<String, Object> order) {
    String items = summarizeItems(order);
    String total = formatMoney(order.get("total_cents"), String.valueOf(order.get("currency")));
    String status = humanizeOrderStatus(text(order.get("status")));
    String payment = humanizePayment(text(order.get("payment_status")));
    String shipment = humanizeShipment(text(order.get("shipment_status")));
    return "Consultamos o pedido "
        + order.get("order_number")
        + ": "
        + items
        + ". Valor total "
        + total
        + ". Status do pedido: "
        + (status != null ? status : "—")
        + "; pagamento: "
        + payment
        + "; envio: "
        + shipment
        + ".";
  }

  @SuppressWarnings("unchecked")
  private static String buildOrderItemsRowsHtml(Map<String, Object> order) {
    Object raw = order.get("items");
    if (!(raw instanceof List<?> list) || list.isEmpty()) {
      return itemRowHtml("—", "—", "—");
    }
    String currency = String.valueOf(order.get("currency"));
    StringBuilder rows = new StringBuilder();
    for (Object row : list) {
      if (!(row instanceof Map<?, ?> item)) {
        continue;
      }
      String name = text(item.get("name"));
      Object qty = item.get("qty");
      String qtyText = qty != null ? String.valueOf(qty) : "1";
      String lineTotal =
          item.containsKey("line_total_cents")
              ? formatMoney(item.get("line_total_cents"), currency)
              : "—";
      rows.append(itemRowHtml(name != null ? name : "Item", qtyText, lineTotal));
    }
    return rows.isEmpty() ? itemRowHtml("—", "—", "—") : rows.toString();
  }

  private static String itemRowHtml(String product, String qty, String lineTotal) {
    return "<tr>"
        + "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;\">"
        + escapeHtml(product)
        + "</td>"
        + "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;text-align:center;width:48px;\">"
        + escapeHtml(qty)
        + "</td>"
        + "<td style=\"padding:8px 10px;border-bottom:1px solid #e5e7eb;color:#374151;text-align:right;white-space:nowrap;\">"
        + escapeHtml(lineTotal)
        + "</td>"
        + "</tr>";
  }

  private static String humanizeOrderStatus(String raw) {
    if (raw == null) {
      return "Em andamento";
    }
    return switch (normalizeToken(raw)) {
      case "new" -> "Novo (recebido)";
      case "processing" -> "Em processamento";
      case "completed" -> "Concluído";
      case "canceled", "cancelled" -> "Cancelado";
      case "closed" -> "Encerrado";
      default -> raw;
    };
  }

  private static String escapeHtml(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }

  @SuppressWarnings("unchecked")
  private static String summarizeItems(Map<String, Object> order) {
    Object raw = order.get("items");
    if (!(raw instanceof List<?> list) || list.isEmpty()) {
      return "sem itens listados no sistema";
    }
    StringBuilder sb = new StringBuilder();
    int shown = 0;
    for (Object row : list) {
      if (!(row instanceof Map<?, ?> item)) {
        continue;
      }
      if (shown > 0) {
        sb.append("; ");
      }
      String name = text(item.get("name"));
      Object qty = item.get("qty");
      sb.append(qty != null ? qty : "1").append("× ").append(name != null ? name : "item");
      shown++;
      if (shown >= 3) {
        if (list.size() > 3) {
          sb.append(" (+").append(list.size() - 3).append(" itens)");
        }
        break;
      }
    }
    return sb.isEmpty() ? "itens do pedido registrados" : sb.toString();
  }

  private static String deliveryAssessment(String rawShipment, int slaDays) {
    String norm = normalizeToken(rawShipment);
    return switch (norm) {
      case "delivered" -> "Pedido consta como entregue no registro da loja.";
      case "shipped" ->
          "Envio já despachado; prazo estimado de até " + slaDays + " dias úteis após a postagem.";
      case "canceled", "cancelled" -> "Envio cancelado no sistema; nossa equipe pode orientar próximos passos.";
      default ->
          "Pedido em preparação ou aguardando despacho, dentro do SLA de entrega de "
              + slaDays
              + " dias úteis.";
    };
  }

  private static String humanizeShipment(String raw) {
    if (raw == null) {
      return "Aguardando atualização";
    }
    return switch (normalizeToken(raw)) {
      case "delivered" -> "Entregue";
      case "shipped" -> "Enviado / em trânsito";
      case "pending", "unfulfilled" -> "Aguardando despacho";
      case "canceled", "cancelled" -> "Cancelado";
      default -> raw;
    };
  }

  private static String humanizePayment(String raw) {
    if (raw == null) {
      return "Em análise";
    }
    return switch (normalizeToken(raw)) {
      case "paid", "captured" -> "Pago / capturado";
      case "pending", "processing", "cod_pending" -> "Pendente";
      case "failed" -> "Falhou";
      case "refunded" -> "Reembolsado";
      case "partially_refunded" -> "Parcialmente reembolsado";
      default -> raw;
    };
  }

  private static String humanizeRefundStatus(String payStatus) {
    if (payStatus == null) {
      return "Em análise";
    }
    return switch (normalizeToken(payStatus)) {
      case "refunded" -> "Reembolso concluído";
      case "partially_refunded" -> "Reembolso parcial registrado";
      default -> "Sem reembolso registrado — em análise pelo suporte";
    };
  }

  private static String formatMoney(Object centsOrTotal, String currency) {
    long cents =
        centsOrTotal instanceof Number n
            ? n.longValue()
            : MoneyUtils.toCents(centsOrTotal);
    NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    String cur = currency != null ? currency.trim().toUpperCase(Locale.ROOT) : "BRL";
    if ("BRL".equals(cur) || cur.isEmpty()) {
      return nf.format(cents / 100.0);
    }
    return cur + " " + String.format(Locale.ROOT, "%.2f", cents / 100.0);
  }

  private static String firstName(String fullName) {
    if (fullName == null || fullName.isBlank()) {
      return "Cliente";
    }
    String trimmed = fullName.trim();
    int space = trimmed.indexOf(' ');
    return space > 0 ? trimmed.substring(0, space) : trimmed;
  }

  private static String normalizeToken(String raw) {
    return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
  }

  private static String text(Object value) {
    if (value == null) {
      return null;
    }
    String s = String.valueOf(value).trim();
    return s.isEmpty() ? null : s;
  }

  private static void putIfBlank(Map<String, Object> vars, String key, Object value) {
    if (text(vars.get(key)) == null && value != null) {
      String asText = value instanceof String s ? s : String.valueOf(value);
      if (!asText.isBlank()) {
        vars.put(key, asText);
      }
    }
  }
}