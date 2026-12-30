package com.acme.ecommerce.mcp.refund.approval;

import java.util.List;

/**
 * Contexto que o aprovador vê antes de decidir: pedido, itens, reembolsos já feitos, histórico de
 * solicitações e a solicitação atual. Gravado como JSON na solicitação; o e-mail e a página de
 * confirmação leem o mesmo conteúdo. Cliente aparece mascarado.
 */
public record RefundApprovalSummary(
    String orderNumber,
    String orderTotal,
    String orderStatus,
    String paymentStatus,
    String shipmentStatus,
    String requestedAmount,
    String currency,
    String reasonId,
    String reasonSummary,
    String claimantMasked,
    String requestedAt,
    List<Item> items,
    List<Refund> refunds,
    List<History> history) {

  public record Item(String name, int qty, String lineTotal) {}

  public record Refund(String at, String amount) {}

  public record History(String at, String status, String amount, String decidedBy) {}
}
