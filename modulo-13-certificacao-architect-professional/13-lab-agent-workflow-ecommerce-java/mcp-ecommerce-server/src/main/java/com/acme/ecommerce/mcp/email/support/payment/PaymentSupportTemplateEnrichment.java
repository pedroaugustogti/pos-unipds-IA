package com.acme.ecommerce.mcp.email.support.payment;

import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.payment.PaymentSnapshotResolver.Snapshot;
import com.acme.ecommerce.mcp.email.support.shared.SupportEnrichmentContext;
import com.acme.ecommerce.mcp.email.support.shared.SupportTemplateEnrichmentStrategy;
import com.acme.ecommerce.mcp.email.support.shared.html.OrderContextMessageBuilder;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import org.springframework.stereotype.Component;

@Component
public class PaymentSupportTemplateEnrichment implements SupportTemplateEnrichmentStrategy {

  private final PaymentSnapshotResolver payments;
  private final OrderContextMessageBuilder contextMessage;

  public PaymentSupportTemplateEnrichment(
      PaymentSnapshotResolver payments, OrderContextMessageBuilder contextMessage) {
    this.payments = payments;
    this.contextMessage = contextMessage;
  }

  @Override
  public String templateId() {
    return EmailTemplateType.SUPPORT_PAYMENT.templateId();
  }

  @Override
  public void enrich(SupportEnrichmentContext context) {
    Snapshot payment = payments.resolve(context);
    TemplateVars vars = context.vars();
    vars.putIfBlank(PaymentTemplateVar.PAYMENT_STATUS, payment.statusLabel());
    vars.putIfBlank(PaymentTemplateVar.PAYMENT_AMOUNT, payment.amount());
    vars.putIfBlank(PaymentTemplateVar.PAYMENT_TRANSACTION_ID, payment.transactionId());
    vars.putIfBlank(PaymentTemplateVar.PAYMENT_METHOD, payment.methodLabel());
    vars.putIfBlank(TemplateVar.SUPPORT_MESSAGE, contextMessage.build(context.order()));
  }
}
