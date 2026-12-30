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

  /** Aprovação já dada e ainda não executada, com os dados para reexecutar o process_refund. */
  public record ReadyToExecute(
      UUID id, String orderRef, String claimantEmail, long amountCents, String currency, String reasonId,
      boolean noticeSent) {}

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
      String orderRef,
      String claimantEmail,
      long amountCents,
      String currency,
      String reasonId,
      String reasonSummary,
      UUID emailId,
      String argsHash,
      String summaryJson) {
    jdbc.update(
        """
        INSERT INTO refund_approval_requests
          (id, order_number, order_ref, claimant_email, amount_cents, currency, reason_id, reason_summary,
           email_id, args_hash, status, summary_json)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)
        """,
        id,
        orderNumber,
        orderRef,
        claimantEmail,
        amountCents,
        currency,
        reasonId,
        reasonSummary,
        emailId,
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

  /** Aprovadas ainda não executadas (ou aguardando pagamento). Só as que têm os dados para reexecutar. */
  public List<ReadyToExecute> findReadyToExecute(int limit) {
    return jdbc.query(
        """
        SELECT id, order_ref, claimant_email, amount_cents, currency, reason_id,
               payment_notice_sent_at IS NOT NULL AS notice_sent
          FROM refund_approval_requests
         WHERE status = 'APPROVED'
           AND execution_status IN ('NOT_EXECUTED', 'WAITING_PAYMENT')
           AND order_ref IS NOT NULL AND claimant_email IS NOT NULL
         ORDER BY decided_at ASC
         LIMIT ?
        """,
        (rs, i) ->
            new ReadyToExecute(
                rs.getObject("id", UUID.class),
                rs.getString("order_ref"),
                rs.getString("claimant_email"),
                rs.getLong("amount_cents"),
                rs.getString("currency").trim(),
                rs.getString("reason_id"),
                rs.getBoolean("notice_sent")),
        limit);
  }

  public void markPaymentNoticeSent(UUID requestId) {
    jdbc.update("UPDATE refund_approval_requests SET payment_notice_sent_at = now() WHERE id = ?", requestId);
  }

  public void markExecuted(UUID requestId, String refundId) {
    jdbc.update(
        """
        UPDATE refund_approval_requests
           SET execution_status = 'EXECUTED', refund_id = ?, executed_at = now(), execution_detail = NULL
         WHERE id = ?
        """,
        refundId,
        requestId);
  }

  /**
   * Fecha o e-mail de entrada que originou a solicitação (AWAITING_APPROVAL → RESOLVED) depois que o reembolso
   * executa. Só age se o e-mail ainda estiver aguardando aprovação e se a solicitação tiver email_id.
   */
  public int resolveEmailForRequest(UUID requestId) {
    return jdbc.update(
        """
        UPDATE emails
           SET status = 'RESOLVED', updated_at = now()
         WHERE status = 'AWAITING_APPROVAL'
           AND id = (SELECT email_id FROM refund_approval_requests WHERE id = ?)
        """,
        requestId);
  }

  public void markWaitingPayment(UUID requestId, String detail) {
    jdbc.update(
        "UPDATE refund_approval_requests SET execution_status = 'WAITING_PAYMENT', execution_detail = ? WHERE id = ?",
        truncate(detail),
        requestId);
  }

  public void markFailed(UUID requestId, String detail) {
    jdbc.update(
        "UPDATE refund_approval_requests SET execution_status = 'FAILED', execution_detail = ? WHERE id = ?",
        truncate(detail),
        requestId);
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

  private static String truncate(String s) {
    return s != null && s.length() > 500 ? s.substring(0, 500) : s;
  }
}
