package com.acme.ecommerce.mcp.email.support.enrich;

import com.acme.ecommerce.mcp.support.MoneyUtils;
import java.util.List;
import java.util.Map;

final class RefundTransactionTotals {

  private RefundTransactionTotals() {}

  @SuppressWarnings("unchecked")
  static long refundedCents(Map<String, Object> order) {
    Object raw = order.get("transactions");
    if (!(raw instanceof List<?> txs)) {
      return 0L;
    }
    return txs.stream()
        .filter(Map.class::isInstance)
        .map(Map.class::cast)
        .filter(t -> "refund".equalsIgnoreCase(String.valueOf(t.get("action"))))
        .mapToLong(t -> MoneyUtils.toCents(t.get("amount_cents")))
        .sum();
  }
}