package com.acme.ecommerce.mcp.email.support.shared.order;

import com.acme.ecommerce.mcp.email.common.template.TemplateVar;
import com.acme.ecommerce.mcp.email.common.template.TemplateVars;
import com.acme.ecommerce.mcp.email.support.shared.format.TemplateVarsMutator;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import org.springframework.stereotype.Component;

@Component
public class SharedCustomerFieldsEnricher {

  public void enrich(TemplateVars vars, OrderDetail order) {
    vars.putIfBlank(
        TemplateVar.CUSTOMER_NAME, TemplateVarsMutator.firstName(order.customer_full_name()));
    vars.putIfBlank(TemplateVar.CUSTOMER_EMAIL, order.customer_email());
    vars.putIfBlank(TemplateVar.ORDER_NUMBER, order.order_number());
  }
}
