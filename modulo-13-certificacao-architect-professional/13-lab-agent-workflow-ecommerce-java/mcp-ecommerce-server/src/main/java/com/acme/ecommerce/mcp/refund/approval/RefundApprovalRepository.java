package com.acme.ecommerce.mcp.refund.approval;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistência de refund_approval_* (banco do inbox). Sem prazo de expiração. */
@Repository
public class RefundApprovalRepository {

  private final JdbcTemplate jdbc;

  public RefundApprovalRepository(@Qualifier("inbox") DataSource inboxDataSource) {
    this.jdbc = new JdbcTemplate(inboxDataSource);
  }

  public record Active(UUID id, String status) {}

  public record HistoryRow(Instant requestedAt, String status, long amountCents, String currency, String decidedBy) {}

  /** Solicitação ainda aberta (PENDING ou NOTIFIED) para estes argumentos. */
  public Optional<Active> findOpen(String argsHash) {
    return jdbc
        .query(
            """
            SELECT id, status FROM refund_approval_requests
             WHERE args_hash = ? AND status IN ('PENDING','NOTIFIED')
             ORDER BY requested_at DESC LIMIT 1
            """,
            (rs, i) -> new Active(rs.getObject("id", UUID.class), rs.getString("status")),
            argsHash)
        .stream()
        .findFirst();
  }

  public void insertRequest(
      UUID id,
      String orderNumber,
      long amountCents,
      String currency,
      String reasonId,
      String argsHash,
      String summaryJson) {
    jdbc.update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, amount_cents, currency, reason_id, args_hash, status, summary_json)
        VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?)
        """,
        id,
        orderNumber,
        amountCents,
        currency,
        reasonId,
        argsHash,
        summaryJson);
  }

  public void insertToken(
      UUID tokenId, UUID requestId, String action, String recipientHash, String tokenHash) {
    jdbc.update(
        """
        INSERT INTO refund_approval_tokens (id, request_id, action, recipient_hash, token_hash)
        VALUES (?, ?, ?, ?, ?)
        """,
        tokenId,
        requestId,
        action,
        recipientHash,
        tokenHash);
  }

  public void markTokenSent(UUID tokenId, String messageId) {
    jdbc.update("UPDATE refund_approval_tokens SET sent_message_id = ? WHERE id = ?", messageId, tokenId);
  }

  public void markNotified(UUID requestId) {
    jdbc.update(
        "UPDATE refund_approval_requests SET status = 'NOTIFIED', notify_error = NULL WHERE id = ? AND status = 'PENDING'",
        requestId);
  }

  public void markNotifyError(UUID requestId, String error) {
    jdbc.update(
        "UPDATE refund_approval_requests SET notify_error = ? WHERE id = ?",
        error != null && error.length() > 500 ? error.substring(0, 500) : error,
        requestId);
  }

  /** Consome uma aprovação APPROVED (uso único no reembolso). Sem janela de tempo. */
  public boolean consumeApproved(String argsHash) {
    List<UUID> consumed =
        jdbc.query(
            """
            UPDATE refund_approval_requests
               SET status = 'CONSUMED', consumed_at = now()
             WHERE id = (
                   SELECT id FROM refund_approval_requests
                    WHERE args_hash = ? AND status = 'APPROVED'
                    ORDER BY decided_at ASC
                    LIMIT 1
                    FOR UPDATE SKIP LOCKED)
            RETURNING id
            """,
            (rs, i) -> rs.getObject("id", UUID.class),
            argsHash);
    return !consumed.isEmpty();
  }

  /** Histórico de solicitações do mesmo pedido, para o aprovador ver o contexto. */
  public List<HistoryRow> historyForOrder(String orderNumber) {
    return jdbc.query(
        """
        SELECT requested_at, status, amount_cents, currency, decided_by
          FROM refund_approval_requests
         WHERE order_number = ?
         ORDER BY requested_at DESC
         LIMIT 10
        """,
        (rs, i) ->
            new HistoryRow(
                rs.getTimestamp("requested_at").toInstant(),
                rs.getString("status"),
                rs.getLong("amount_cents"),
                rs.getString("currency").trim(),
                rs.getString("decided_by")),
        orderNumber);
  }
}
