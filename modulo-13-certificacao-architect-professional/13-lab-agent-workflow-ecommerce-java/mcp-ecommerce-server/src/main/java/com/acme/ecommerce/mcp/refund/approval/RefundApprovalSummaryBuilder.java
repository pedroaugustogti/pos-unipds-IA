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
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Monta o {@link RefundApprovalSummary} a partir do pedido e do histórico já lidos. */
@Component
public class RefundApprovalSummaryBuilder {

  private static final DateTimeFormatter FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
          .withZone(ZoneId.of("America/Sao_Paulo"));

  public RefundApprovalSummary build(
      SalesOrderEntity order,
      List<OrderItemEntity> items,
      List<PaymentTransactionEntity> txs,
      List<RefundApprovalRepository.HistoryRow> history,
      long amountCents,
      String currency,
      String reasonId,
      String claimantEmail,
      Instant requestedAt) {
    String cur = currency.toUpperCase(Locale.ROOT);
    return new RefundApprovalSummary(
        order.getOrderNumber(),
        OrderMoneyFormat.format(MoneyUtils.toCents(order.getGrandTotal()), order.getCurrency()),
        order.getStatus(),
        order.getPaymentStatus(),
        order.getShipmentStatus(),
        OrderMoneyFormat.format(amountCents, cur),
        cur,
        reasonId,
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
                        t.getCreatedAt() == null ? "—" : FMT.format(t.getCreatedAt()),
                        OrderMoneyFormat.format(MoneyUtils.toCents(t.getAmount()), order.getCurrency())))
            .toList(),
        history.stream()
            .map(
                h ->
                    new RefundApprovalSummary.History(
                        FMT.format(h.requestedAt()),
                        h.status(),
                        OrderMoneyFormat.format(h.amountCents(), h.currency()),
                        h.decidedBy() == null ? "—" : h.decidedBy()))
            .toList());
  }
}
