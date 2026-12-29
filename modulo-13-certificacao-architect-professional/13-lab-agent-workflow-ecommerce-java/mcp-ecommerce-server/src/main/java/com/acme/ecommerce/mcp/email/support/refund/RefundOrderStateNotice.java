package com.acme.ecommerce.mcp.email.support.refund;

import com.acme.ecommerce.mcp.email.support.shared.label.PaymentStatusLabel;
import com.acme.ecommerce.mcp.email.support.shared.label.ShipmentStatusLabel;
import com.acme.ecommerce.mcp.purchase.dto.OrderToolViews.OrderDetail;
import java.util.Optional;

/**
 * Aviso quando o estado do pedido não condiz com um pedido entregue (ainda não despachado). Evita
 * responder um pedido de reembolso por defeito sem apontar a divergência ao cliente.
 */
final class RefundOrderStateNotice {

  private RefundOrderStateNotice() {}

  static Optional<String> forOrder(OrderDetail order) {
    if (!ShipmentStatusLabel.isAwaitingDispatch(order.shipment_status())) {
      return Optional.empty();
    }
    String state =
        PaymentStatusLabel.isAwaitingConfirmation(order.payment_status())
            ? RefundCopy.NOTICE_NOT_DISPATCHED_NOT_PAID
            : RefundCopy.NOTICE_NOT_DISPATCHED;
    return Optional.of(state + RefundCopy.NOTICE_ASK_CONFIRMATION);
  }
}
