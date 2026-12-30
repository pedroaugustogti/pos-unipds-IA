package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.ecommerce.mcp.EcommerceMcpApplication;
import com.acme.lab.inbox.approval.ApprovalTokens;
import java.time.Instant;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Uso único da aprovação contra o banco do inbox (SQL real). Exige {@code -Dacme.live.approval-db=true}.
 * Número de pedido fictício; as linhas são removidas ao final.
 */
@SpringBootTest(classes = EcommerceMcpApplication.class)
@EnabledIfSystemProperty(named = "acme.live.approval-db", matches = "true")
class RefundApprovalConsumeLiveTest {

  private static final String ORDER = "ORD-TESTE-CONSUMO-" + System.currentTimeMillis();
  private static final String CLAIMANT = "cliente-teste@example.invalid";

  @Autowired private RefundApprovalService service;
  @Autowired @Qualifier("inbox") private DataSource inbox;

  private JdbcTemplate jdbc() {
    return new JdbcTemplate(inbox);
  }

  @AfterEach
  void cleanup() {
    jdbc().update("DELETE FROM refund_approval_requests WHERE order_number = ?", ORDER);
  }

  private void insertApproved() {
    jdbc().update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, amount_cents, currency, reason_id, args_hash, status, summary_json,
           decided_by, decided_at)
        VALUES (?, ?, 15000, 'BRL', 'teste-consumo', ?, 'APPROVED', '{}', 'teste', ?)
        """,
        UUID.randomUUID(),
        ORDER,
        ApprovalTokens.argsHash(ORDER, CLAIMANT, 15000, "BRL", "teste-consumo"),
        java.sql.Timestamp.from(Instant.now()));
  }

  @Test
  void approvalIsConsumedOnlyOnce() {
    insertApproved();

    assertThat(service.consumeApproval(ORDER, CLAIMANT, 15000, "BRL", "teste-consumo")).isTrue();
    assertThat(service.consumeApproval(ORDER, CLAIMANT, 15000, "BRL", "teste-consumo")).isFalse();
  }

  @Test
  void notApprovedRequestIsNotConsumed() {
    jdbc().update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, amount_cents, currency, reason_id, args_hash, status, summary_json)
        VALUES (?, ?, 15000, 'BRL', 'teste-consumo', ?, 'NOTIFIED', '{}')
        """,
        UUID.randomUUID(),
        ORDER,
        ApprovalTokens.argsHash(ORDER, CLAIMANT, 15000, "BRL", "teste-consumo"));

    assertThat(service.consumeApproval(ORDER, CLAIMANT, 15000, "BRL", "teste-consumo")).isFalse();
  }
}
