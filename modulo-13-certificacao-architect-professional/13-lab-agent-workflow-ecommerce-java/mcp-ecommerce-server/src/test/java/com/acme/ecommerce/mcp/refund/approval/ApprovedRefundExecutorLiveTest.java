package com.acme.ecommerce.mcp.refund.approval;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.ecommerce.mcp.EcommerceMcpApplication;
import com.acme.lab.inbox.approval.ApprovalTokens;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * Execução automática contra o banco do inbox e o processRefund real. Exige {@code -Dacme.live.approval-db=true}.
 * Usa um pedido que não existe (99999999): o processRefund recusa antes de qualquer escrita, então nenhum dado
 * da loja muda. O agendamento fica longo para o teste controlar o ciclo.
 */
@SpringBootTest(
    classes = EcommerceMcpApplication.class,
    properties = "acme.refund-approval.execution-interval-ms=3600000")
@EnabledIfSystemProperty(named = "acme.live.approval-db", matches = "true")
class ApprovedRefundExecutorLiveTest {

  private static final String ORDER_REF = "99999999";
  private static final String CLAIMANT = "cliente-teste@example.invalid";

  @Autowired private ApprovedRefundExecutor executor;
  @Autowired @Qualifier("inbox") private DataSource inbox;

  private final UUID id = UUID.randomUUID();

  private JdbcTemplate jdbc() {
    return new JdbcTemplate(inbox);
  }

  @AfterEach
  void cleanup() {
    jdbc().update("DELETE FROM refund_approval_requests WHERE id = ?", id);
  }

  @Test
  void approvedRequestForMissingOrderIsMarkedFailedWithoutTouchingTheStore() {
    jdbc().update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, order_ref, claimant_email, amount_cents, currency, reason_id, args_hash, status,
           summary_json, decided_by, decided_at)
        VALUES (?, ?, ?, ?, 15000, 'BRL', 'teste-exec', ?, 'APPROVED', '{}', 'teste', now())
        """,
        id,
        ORDER_REF,
        ORDER_REF,
        CLAIMANT,
        ApprovalTokens.argsHash(ORDER_REF, CLAIMANT, 15000, "BRL", "teste-exec"));

    executor.runCycle();

    String status = jdbc().queryForObject(
        "SELECT execution_status FROM refund_approval_requests WHERE id = ?", String.class, id);
    String detail = jdbc().queryForObject(
        "SELECT execution_detail FROM refund_approval_requests WHERE id = ?", String.class, id);
    assertThat(status).isEqualTo("FAILED");
    assertThat(detail).contains("não encontrado");
  }
}
