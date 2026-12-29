package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentContext;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateEnrichmentStrategy;
import com.acme.ecommerce.mcp.email.support.shared.format.OrderMoneyFormat;
import com.acme.ecommerce.mcp.email.support.shared.html.OrderContextMessageBuilder;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import org.springframework.stereotype.Component;

@Component
public class RefundSupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  private final RefundTransactionTotals refundTotals;
  private final OrderContextMessageBuilder contextMessage;

  public RefundSupportTemplateEnrichment(
      RefundTransactionTotals refundTotals, OrderContextMessageBuilder contextMessage) {
    this.refundTotals = refundTotals;
    this.contextMessage = contextMessage;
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

    long refundedCents = refundTotals.refundedCents(order);
    // Sem refund registrado, mostrar o total do pedido lê como promessa de reembolso integral.
    vars.putIfBlank(
        RefundTemplateVar.REFUND_AMOUNT,
        refundedCents > 0
            ? OrderMoneyFormat.format(refundedCents, context.currency())
            : RefundCopy.AMOUNT_PENDING_REVIEW);
    vars.putIfBlank(RefundTemplateVar.REFUND_REASON, RefundCopy.DEFAULT_REFUND_REASON);
    vars.putIfBlank(TemplateVar.SUPPORT_MESSAGE, contextMessage.build(order));
  }
}
