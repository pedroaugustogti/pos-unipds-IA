package com.acme.ecommerce.mcp.refund.approval;

import java.util.Locale;
import java.util.Map;

/**
 * Rótulos em PT-BR para os códigos brutos que o aprovador vê no e-mail. Código desconhecido volta
 * como veio (sem inventar rótulo); nulo ou vazio vira "—".
 */
public final class RefundApprovalLabels {

  static final String EMPTY = "—";

  private static final Map<String, String> ORDER_STATUS =
      Map.of(
          "new", "Novo",
          "pending", "Pendente",
          "processing", "Em processamento",
          "complete", "Concluído",
          "completed", "Concluído",
          "canceled", "Cancelado",
          "closed", "Fechado",
          "holded", "Em espera",
          "refunded", "Reembolsado");

  // Map.ofEntries: mais de 10 pares, que é o limite de Map.of.
  private static final Map<String, String> PAYMENT_STATUS =
      Map.ofEntries(
          Map.entry("paid", "Pago"),
          Map.entry("captured", "Pago"),
          Map.entry("stripe_captured", "Pago (Stripe)"),
          Map.entry("authorized", "Autorizado"),
          Map.entry("cod_pending", "Pagamento na entrega, aguardando"),
          Map.entry("pending", "Pendente"),
          Map.entry("processing", "Em processamento"),
          Map.entry("partially_refunded", "Parcialmente reembolsado"),
          Map.entry("stripe_partial_refunded", "Parcialmente reembolsado (Stripe)"),
          Map.entry("stripe_refunded", "Reembolsado (Stripe)"),
          Map.entry("refunded", "Reembolsado"),
          Map.entry("failed", "Falhou"));

  private static final Map<String, String> SHIPMENT_STATUS =
      Map.of(
          "pending", "Aguardando envio",
          "not_shipped", "Não enviado",
          "shipped", "Enviado",
          "delivered", "Entregue",
          "returned", "Devolvido");

  private static final Map<String, String> APPROVAL_STATUS =
      Map.of(
          "PENDING", "Aguardando decisão",
          "NOTIFIED", "E-mail de aprovação enviado",
          "APPROVED", "Aprovado",
          "REJECTED", "Recusado",
          "CONSUMED", "Aprovação usada",
          "EXPIRED", "Expirado");

  private static final Map<String, String> REASON =
      Map.of(
          "customer_request", "Solicitação do cliente",
          "customer_requested", "Solicitação do cliente",
          "defect", "Produto com defeito",
          "damaged", "Produto danificado",
          "wrong_item", "Item errado",
          "not_delivered", "Não entregue",
          "other", "Outro motivo");

  private RefundApprovalLabels() {}

  public static String orderStatus(String raw) {
    return label(ORDER_STATUS, raw);
  }

  public static String paymentStatus(String raw) {
    return label(PAYMENT_STATUS, raw);
  }

  public static String shipmentStatus(String raw) {
    return label(SHIPMENT_STATUS, raw);
  }

  public static String approvalStatus(String raw) {
    return label(APPROVAL_STATUS, raw);
  }

  public static String reason(String raw) {
    return label(REASON, raw);
  }

  /**
   * Motivo para o aprovador: o resumo do cliente (do e-mail) quando existir, com o código padronizado
   * entre parênteses; sem resumo, só o rótulo do código.
   */
  public static String reasonText(String reasonSummary, String reasonId) {
    String label = reason(reasonId);
    if (reasonSummary == null || reasonSummary.isBlank()) {
      return label;
    }
    return reasonSummary.strip() + " (" + label + ")";
  }

  private static String label(Map<String, String> table, String raw) {
    if (raw == null || raw.isBlank()) {
      return EMPTY;
    }
    String key = raw.strip();
    String found = table.get(key.toLowerCase(Locale.ROOT));
    if (found == null) {
      found = table.get(key);
    }
    return found != null ? found : key;
  }
}
