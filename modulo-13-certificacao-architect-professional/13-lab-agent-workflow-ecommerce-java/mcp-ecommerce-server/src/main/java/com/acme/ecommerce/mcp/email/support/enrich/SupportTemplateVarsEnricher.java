package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.config.AcmeMcpProperties;
import com.acme.ecommerce.mcp.domain.EvershopOrderService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Orquestra lookup_order + estratégias por {@link SupportEmailTemplate}. */
@Component
public class SupportTemplateVarsEnricher {

  private final EvershopOrderService orders;
  private final AcmeMcpProperties properties;
  private final Map<SupportEmailTemplate, SupportTemplateEnrichmentStrategy> strategies;

  public SupportTemplateVarsEnricher(
      EvershopOrderService orders,
      AcmeMcpProperties properties,
      List<SupportTemplateEnrichmentStrategy> strategyList) {
    this.orders = orders;
    this.properties = properties;
    this.strategies =
        strategyList.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    SupportTemplateEnrichmentStrategy::template, Function.identity()));
  }

  public Map<String, Object> enrich(String templateId, Map<String, Object> vars, String recipientEmail) {
    return SupportEmailTemplate.fromId(templateId)
        .flatMap(template -> buildContext(template, vars, recipientEmail))
        .map(this::applyEnrichment)
        .orElse(vars);
  }

  private Optional<SupportEnrichmentContext> buildContext(
      SupportEmailTemplate template, Map<String, Object> vars, String recipientEmail) {
    String orderRef = SupportText.text(vars.get("order_number"));
    if (orderRef == null) {
      return Optional.empty();
    }
    return orders
        .findOrder(orderRef)
        .filter(order -> OrderOwnershipGate.allows(order, recipientEmail))
        .map(
            order ->
                new SupportEnrichmentContext(
                    template,
                    new HashMap<>(vars),
                    order,
                    orderRef,
                    recipientEmail,
                    orders,
                    properties.deliverySlaDays()));
  }

  private Map<String, Object> applyEnrichment(SupportEnrichmentContext context) {
    SharedCustomerFieldsEnricher.enrich(context.vars(), context.order());
    SupportTemplateEnrichmentStrategy strategy =
        Optional.ofNullable(strategies.get(context.template()))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "Sem estratégia de enrich para template " + context.template()));
    strategy.enrich(context);
    return context.vars();
  }
}