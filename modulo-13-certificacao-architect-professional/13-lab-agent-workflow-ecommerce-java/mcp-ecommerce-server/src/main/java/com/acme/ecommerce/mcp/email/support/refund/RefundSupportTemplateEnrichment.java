package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentContext;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateEnrichmentStrategy;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTableEnricher;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import org.springframework.stereotype.Component;

/**
 * Enriquece o support-refund: caixa do reembolso (status, valor, motivo) e o resumo do pedido em
 * tabela. {@code support_message} fica só para texto livre do agente.
 */
@Component
public class RefundSupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  private final RefundTransactionTotals refundTotals;
  private final OrderSummaryTableEnricher orderSummary;

  public RefundSupportTemplateEnrichment(
      RefundTransactionTotals refundTotals, OrderSummaryTableEnricher orderSummary) {
    this.refundTotals = refundTotals;
    this.orderSummary = orderSummary;
  }

  @Override
  public String templateId() {
    return EmailTemplateType.SUPPORT_REFUND.templateId();
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    OrderDetail order = context.order();
    TemplateVars vars = context.vars();
    vars.putIfBlank(RefundTemplateVar.REFUND_STATUS, RefundStatusLabel.humanize(order.payment_status()));
    vars.putIfBlank(RefundTemplateVar.REFUND_AMOUNT, refundAmountLabel(order, context.currency()));
    vars.putIfBlank(RefundTemplateVar.REFUND_REASON, RefundCopy.DEFAULT_REFUND_REASON);
    orderSummary.apply(vars, order);
  }

  /** Sem refund registrado, mostrar o total do pedido leria como promessa de reembolso integral. */
  private String refundAmountLabel(OrderDetail order, String currency) {
    long refundedCents = refundTotals.refundedCents(order);
    return refundedCents > 0
        ? OrderMoneyFormat.format(refundedCents, currency)
        : RefundCopy.AMOUNT_PENDING_REVIEW;
  }
}
