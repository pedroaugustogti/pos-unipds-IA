package com.acme.lab.refund.approval;

import java.util.Optional;

/** Status de pagamento atual do pedido (fonte: evershop). Interface para os testes trocarem a fonte. */
public interface OrderPaymentReader {

  /** payment_status bruto do pedido, ou vazio se o pedido não existe. */
  Optional<String> paymentStatus(String orderNumber);
}
