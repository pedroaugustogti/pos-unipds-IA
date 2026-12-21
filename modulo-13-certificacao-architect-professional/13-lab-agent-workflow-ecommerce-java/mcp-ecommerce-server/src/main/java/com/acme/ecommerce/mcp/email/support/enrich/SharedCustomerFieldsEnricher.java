package com.acme.ecommerce.mcp.email.support.enrich;

import java.util.Map;

final class SharedCustomerFieldsEnricher {

  private SharedCustomerFieldsEnricher() {}

  static void enrich(Map<String, Object> vars, Map<String, Object> order) {
    TemplateVarsMutator.putIfBlank(
        vars, "customer_name", TemplateVarsMutator.firstName((String) order.get("customer_full_name")));
    TemplateVarsMutator.putIfBlank(vars, "customer_email", order.get("customer_email"));
    TemplateVarsMutator.putIfBlank(vars, "order_number", order.get("order_number"));
  }
}