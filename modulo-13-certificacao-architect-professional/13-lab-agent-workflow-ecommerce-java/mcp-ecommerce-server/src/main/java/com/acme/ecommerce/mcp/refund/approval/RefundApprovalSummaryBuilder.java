package com.acme.ecommerce.mcp.refund.approval;

import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.payments.entity.PaymentTransactionEntity;
import com.acme.ecommerce.mcp.purchase.entity.OrderItemEntity;
import com.acme.ecommerce.mcp.purchase.entity.SalesOrderEntity;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import com.acme.ecommerce.mcp.support.PiiUtils;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Monta o {@link RefundApprovalSummary} a partir do pedido e do histórico já lido. Status e motivo
 * saem em PT-BR (ver {@link RefundApprovalLabels}); o histórico começa pela solicitação atual.
 */
@Component
public class RefundApprovalSummaryBuilder {

  private static final DateTimeFormatter FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
          .withZone(ZoneId.of("America/Sao_Paulo"));

  public RefundApprovalSummary build(
      SalesOrderEntity order,
      List<OrderItemEntity> items,
      List<PaymentTransactionEntity> txs,
      List<RefundApprovalRepository.HistoryRow> priorRequests,
      long amountCents,
      String currency,
      String reasonId,
      String reasonSummary,
      String claimantEmail,
      Instant requestedAt) {
    String cur = currency.toUpperCase(Locale.ROOT);
    String amount = OrderMoneyFormat.format(amountCents, cur);
    List<RefundApprovalSummary.History> history = new ArrayList<>();
    history.add(
        new RefundApprovalSummary.History(
            FMT.format(requestedAt),
            RefundApprovalLabels.approvalStatus("PENDING"),
            amount,
            RefundApprovalLabels.EMPTY));
    for (RefundApprovalRepository.HistoryRow h : priorRequests) {
      history.add(
          new RefundApprovalSummary.History(
              FMT.format(h.requestedAt()),
              RefundApprovalLabels.approvalStatus(h.status()),
              OrderMoneyFormat.format(h.amountCents(), h.currency()),
              h.decidedBy() == null ? RefundApprovalLabels.EMPTY : h.decidedBy()));
    }
    return new RefundApprovalSummary(
        order.getOrderNumber(),
        OrderMoneyFormat.format(MoneyUtils.toCents(order.getGrandTotal()), order.getCurrency()),
        RefundApprovalLabels.orderStatus(order.getStatus()),
        RefundApprovalLabels.paymentStatus(order.getPaymentStatus()),
        RefundApprovalLabels.shipmentStatus(order.getShipmentStatus()),
        amount,
        cur,
        reasonId,
        reasonSummary == null || reasonSummary.isBlank() ? null : reasonSummary.strip(),
        PiiUtils.maskEmail(claimantEmail),
        FMT.format(requestedAt),
        items.stream()
            .map(
                i ->
                    new RefundApprovalSummary.Item(
                        i.getProductName(),
                        i.getQty() == null ? 0 : i.getQty(),
                        OrderMoneyFormat.format(MoneyUtils.toCents(i.getLineTotal()), order.getCurrency())))
            .toList(),
        txs.stream()
            .filter(t -> "refund".equalsIgnoreCase(t.getPaymentAction()))
            .map(
                t ->
                    new RefundApprovalSummary.Refund(
                        t.getCreatedAt() == null ? RefundApprovalLabels.EMPTY : FMT.format(t.getCreatedAt()),
                        OrderMoneyFormat.format(MoneyUtils.toCents(t.getAmount()), order.getCurrency())))
            .toList(),
        history);
  }
}
