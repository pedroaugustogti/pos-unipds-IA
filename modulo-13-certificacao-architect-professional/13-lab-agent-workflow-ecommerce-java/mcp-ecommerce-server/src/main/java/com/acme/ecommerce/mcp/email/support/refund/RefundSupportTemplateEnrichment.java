package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentContext;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateEnrichmentStrategy;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTableEnricher;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderSummaryTemplateVar;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import java.util.Set;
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
  public Set<String> rawHtmlKeys() {
    return Set.of(
        OrderSummaryTemplateVar.ORDER_ITEMS_ROWS,
        RefundTemplateVar.REFUND_NOTICE_HTML,
        RefundTemplateVar.REFUND_NEXT_STEPS_HTML);
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    OrderDetail order = context.order();
    TemplateVars vars = context.vars();
    long refundedCents = refundTotals.refundedCents(order);
    vars.putIfBlank(
        RefundTemplateVar.REFUND_STATUS, RefundStatusLabel.humanize(order.payment_status()));
    vars.putIfBlank(
        RefundTemplateVar.REFUND_AMOUNT, refundAmountLabel(refundedCents, context.currency()));
    vars.putIfBlank(RefundTemplateVar.REFUND_REASON, RefundCopy.DEFAULT_REFUND_REASON);
    applyGuidance(vars, order, refundedCents);
    orderSummary.apply(vars, order);
  }

  /** Aviso de divergência e próximos passos saem do estado do pedido, nunca do modelo. */
  private static void applyGuidance(TemplateVars vars, OrderDetail order, long refundedCents) {
    boolean refunded = refundedCents > 0;
    if (!refunded) {
      RefundOrderStateNotice.forOrder(order)
          .map(RefundGuidanceHtml::notice)
          .ifPresent(html -> vars.putIfBlank(RefundTemplateVar.REFUND_NOTICE_HTML, html));
    }
    vars.putIfBlank(
        RefundTemplateVar.REFUND_NEXT_STEPS_HTML,
        RefundGuidanceHtml.steps(
            refunded ? RefundCopy.NEXT_STEPS_REFUNDED : RefundCopy.NEXT_STEPS_UNDER_REVIEW));
  }

  /** Sem refund registrado, mostrar o total do pedido leria como promessa de reembolso integral. */
  private static String refundAmountLabel(long refundedCents, String currency) {
    return refundedCents > 0
        ? OrderMoneyFormat.format(refundedCents, currency)
        : RefundCopy.AMOUNT_PENDING_REVIEW;
  }
}
