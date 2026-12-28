package com.acme.ecommerce.mcp.email.support.shared.order;

import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.support.OrderOwnership;
import org.springframework.stereotype.Component;

@Component
public class OrderOwnershipGate {

  public boolean allows(OrderDetail order, String recipientEmail) {
    String claim = recipientEmail == null ? "" : recipientEmail.trim();
    if (claim.isEmpty()) {
      return true;
    }
    return OrderOwnership.assertOrderClaimant(order.customer_email(), claim).ok();
  }
}
