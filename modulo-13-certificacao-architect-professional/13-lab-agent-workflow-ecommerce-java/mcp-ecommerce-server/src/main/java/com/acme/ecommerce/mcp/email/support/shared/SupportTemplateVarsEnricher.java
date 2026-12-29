package com.acme.ecommerce.mcp.email.support.shared;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.order.OrderOwnershipGate;
import com.acme.ecommerce.mcp.email.support.shared.order.SharedCustomerFieldsEnricher;
import com.acme.ecommerce.mcp.email.typed.shared.EmailTemplateType;
import com.acme.ecommerce.mcp.purchase.service.PurchaseOrderService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Orquestra lookup_order + estratégias por template de suporte. */
@Component
public class SupportTemplateVarsEnricher {

  private final PurchaseOrderService orders;
  private final AcmeMcpProperties properties;
  private final OrderOwnershipGate ownership;
  private final SharedCustomerFieldsEnricher customerFields;
  private final Map<String, SupportTemplateEnrichmentStrategy> strategies;

  public SupportTemplateVarsEnricher(
      PurchaseOrderService orders,
      AcmeMcpProperties properties,
      OrderOwnershipGate ownership,
      SharedCustomerFieldsEnricher customerFields,
      List<SupportTemplateEnrichmentStrategy> strategyList) {
    this.orders = orders;
    this.properties = properties;
    this.ownership = ownership;
    this.customerFields = customerFields;
    this.strategies =
        strategyList.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    SupportTemplateEnrichmentStrategy::templateId, Function.identity()));
  }

  public Map<String, Object> enrich(String templateId, Map<String, Object> vars, String recipientEmail) {
    return enrich(templateId, TemplateVars.fromMap(vars), recipientEmail).toMap();
  }

  public TemplateVars enrich(String templateId, TemplateVars vars, String recipientEmail) {
    if (!EmailTemplateType.fromTemplateId(templateId).map(EmailTemplateType::supportReply).orElse(false)) {
      return vars;
    }
    TemplateVars safeVars = withoutAgentRawHtml(templateId, vars);
    return buildContext(templateId, safeVars, recipientEmail)
        .map(this::applyEnrichment)
        .orElse(safeVars);
  }

  /** HTML sem escape nunca vem do agente: mesmo sem enrich (pedido de outro cliente), sai vazio. */
  private TemplateVars withoutAgentRawHtml(String templateId, TemplateVars vars) {
    TemplateVars copy = vars.copy();
    Optional.ofNullable(strategies.get(templateId))
        .ifPresent(strategy -> copy.removeAll(strategy.rawHtmlKeys()));
    return copy;
  }

  private Optional<SupportEnrichmentContext> buildContext(
      String templateId, TemplateVars vars, String recipientEmail) {
    String orderRef = vars.get(TemplateVar.ORDER_NUMBER);
    if (orderRef == null) {
      return Optional.empty();
    }
    return orders
        .findOrderDetail(orderRef)
        .filter(order -> ownership.allows(order, recipientEmail))
        .map(
            order ->
                new SupportEnrichmentContext(
                    templateId,
                    vars.copy(),
                    order,
                    orderRef,
                    recipientEmail,
                    properties.deliverySlaDays()));
  }

  private TemplateVars applyEnrichment(SupportEnrichmentContext context) {
    customerFields.enrich(context.vars(), context.order());
    SupportTemplateEnrichmentStrategy strategy =
        Optional.ofNullable(strategies.get(context.templateId()))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        SupportEnrichmentCopy.MISSING_STRATEGY + context.templateId()));
    strategy.enrich(context);
    return context.vars();
  }
}
