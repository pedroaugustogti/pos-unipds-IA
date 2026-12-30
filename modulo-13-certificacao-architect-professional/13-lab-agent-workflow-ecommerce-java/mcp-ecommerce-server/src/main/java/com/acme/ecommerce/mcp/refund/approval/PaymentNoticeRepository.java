package com.acme.ecommerce.mcp.refund.approval;

import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Reserva persistente do aviso "pagamento não confirmado": uma reserva por caso (email_id). */
@Repository
public class PaymentNoticeRepository {

  private final JdbcTemplate jdbc;

  public PaymentNoticeRepository(@Qualifier("inbox") DataSource inboxDataSource) {
    this.jdbc = new JdbcTemplate(inboxDataSource);
  }

  /** Reserva o caso. Retorna true só para quem fez a reserva; um caso já reservado retorna false. */
  public boolean claim(UUID emailId, String orderNumber) {
    return jdbc.update(
            """
            INSERT INTO payment_not_confirmed_notices (email_id, order_number)
            VALUES (?, ?)
            ON CONFLICT (email_id) DO NOTHING
            """,
            emailId,
            orderNumber)
        == 1;
  }

  /** Libera a reserva quando o envio falhou, para uma nova tentativa. */
  public void release(UUID emailId) {
    jdbc.update("DELETE FROM payment_not_confirmed_notices WHERE email_id = ?", emailId);
  }
}
