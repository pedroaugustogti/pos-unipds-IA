package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.email.support.enrich.PaymentSnapshotResolver.Snapshot;
import org.springframework.stereotype.Component;

@Component
public class PaymentSupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  @Override
  public SupportEmailTemplate template() {
    return SupportEmailTemplate.PAYMENT;
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    Snapshot payment = PaymentSnapshotResolver.resolve(context);
    var vars = context.vars();
    TemplateVarsMutator.putIfBlank(vars, "payment_status", payment.statusLabel());
    TemplateVarsMutator.putIfBlank(vars, "payment_amount", payment.amount());
    TemplateVarsMutator.putIfBlank(vars, "payment_transaction_id", payment.transactionId());
    TemplateVarsMutator.putIfBlank(vars, "payment_method", payment.methodLabel());
    TemplateVarsMutator.putIfBlank(vars, "support_message", OrderContextMessageBuilder.build(context.order()));
  }
}