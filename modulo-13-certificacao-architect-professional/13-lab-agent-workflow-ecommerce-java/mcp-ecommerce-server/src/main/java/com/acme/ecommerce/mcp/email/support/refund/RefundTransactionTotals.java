package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.PaymentTransaction;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RefundTransactionTotals {

  static final String ACTION_REFUND = "refund";

  public long refundedCents(OrderDetail order) {
    List<PaymentTransaction> txs = order.transactions();
    if (txs == null || txs.isEmpty()) {
      return 0L;
    }
    return txs.stream()
        .filter(t -> ACTION_REFUND.equalsIgnoreCase(t.action()))
        .mapToLong(PaymentTransaction::amount_cents)
        .sum();
  }
}
