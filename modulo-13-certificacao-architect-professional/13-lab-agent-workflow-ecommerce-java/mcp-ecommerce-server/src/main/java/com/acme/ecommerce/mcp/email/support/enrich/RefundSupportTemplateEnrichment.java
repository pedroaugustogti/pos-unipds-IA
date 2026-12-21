package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.email.support.enrich.label.RefundStatusLabel;
import com.acme.ecommerce.mcp.support.MoneyUtils;
import org.springframework.stereotype.Component;

@Component
public class RefundSupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  private static final String DEFAULT_REFUND_REASON = "Consulta de suporte sobre reembolso";

  @Override
  public SupportEmailTemplate template() {
    return SupportEmailTemplate.REFUND;
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    var order = context.order();
    var vars = context.vars();
    String payStatus = SupportText.text(order.get("payment_status"));
    TemplateVarsMutator.putIfBlank(vars, "refund_status", RefundStatusLabel.humanize(payStatus));

    long refundedCents = RefundTransactionTotals.refundedCents(order);
    long displayCents =
        refundedCents > 0 ? refundedCents : MoneyUtils.toCents(order.get("total_cents"));
    TemplateVarsMutator.putIfBlank(
        vars, "refund_amount", OrderMoneyFormat.format(displayCents, context.currency()));
    TemplateVarsMutator.putIfBlank(vars, "refund_reason", DEFAULT_REFUND_REASON);
    TemplateVarsMutator.putIfBlank(vars, "support_message", OrderContextMessageBuilder.build(order));
  }
}