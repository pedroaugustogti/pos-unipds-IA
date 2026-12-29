package com.acme.ecommerce.mcp.email.support.refund;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import java.util.List;
import org.junit.jupiter.api.Test;

class RefundOrderStateNoticeTest {

  @Test
  void notDispatchedAndCashOnDeliveryPending() {
    assertThat(RefundOrderStateNotice.forOrder(order("pending", "cod_pending")))
        .hasValue(RefundCopy.NOTICE_NOT_DISPATCHED_NOT_PAID + RefundCopy.NOTICE_ASK_CONFIRMATION);
  }

  @Test
  void notDispatchedButPaid() {
    assertThat(RefundOrderStateNotice.forOrder(order("unfulfilled", "paid")))
        .hasValue(RefundCopy.NOTICE_NOT_DISPATCHED + RefundCopy.NOTICE_ASK_CONFIRMATION);
  }

  @Test
  void noNoticeOnceShippedOrDelivered() {
    assertThat(RefundOrderStateNotice.forOrder(order("shipped", "cod_pending"))).isEmpty();
    assertThat(RefundOrderStateNotice.forOrder(order("delivered", "paid"))).isEmpty();
    assertThat(RefundOrderStateNotice.forOrder(order(null, "paid"))).isEmpty();
  }

  private static OrderDetail order(String shipmentStatus, String paymentStatus) {
    return new OrderDetail(
        "1", "10003", "10003", "uuid", "1", "c@example.com", "Cliente", "new", paymentStatus,
        shipmentStatus, "BRL", 124.9, 12490L, "cod", "Na entrega", List.of(), List.of(), null,
        null);
  }
}
