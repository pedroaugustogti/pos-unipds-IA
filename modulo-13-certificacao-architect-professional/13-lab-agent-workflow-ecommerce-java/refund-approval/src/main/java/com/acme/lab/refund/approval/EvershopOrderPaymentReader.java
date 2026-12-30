package com.acme.lab.refund.approval;

import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Lê payment_status do pedido no evershop (somente leitura). */
@Component
class EvershopOrderPaymentReader implements OrderPaymentReader {

  private final JdbcTemplate evershop;

  EvershopOrderPaymentReader(@Qualifier("evershopJdbc") JdbcTemplate evershop) {
    this.evershop = evershop;
  }

  @Override
  public Optional<String> paymentStatus(String orderNumber) {
    List<String> rows =
        evershop.queryForList(
            "SELECT payment_status FROM \"order\" WHERE order_number = ?", String.class, orderNumber);
    return rows.stream().findFirst();
  }
}
