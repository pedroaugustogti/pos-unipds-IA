package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.support.OrderOwnership;
import java.util.Map;

final class OrderOwnershipGate {

  private OrderOwnershipGate() {}

  static boolean allows(Map<String, Object> order, String recipientEmail) {
    String claim = recipientEmail == null ? "" : recipientEmail.trim();
    if (claim.isEmpty()) {
      return true;
    }
    return OrderOwnership.assertOrderClaimant((String) order.get("customer_email"), claim).ok();
  }
}