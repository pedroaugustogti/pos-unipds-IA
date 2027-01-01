package com.acme.lab.refund.approval;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Acesso às tabelas refund_approval_* (banco do inbox). Todas as mudanças de estado são condicionais. */
@Repository
class ApprovalRepository {

  private final JdbcTemplate jdbc;

  ApprovalRepository(@Qualifier("inboxJdbc") JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  record RequestRow(UUID id, String orderNumber, String status, String argsHash, String summaryJson) {}

  record TokenRow(UUID id, UUID requestId, String action, boolean used) {}

  Optional<RequestRow> findRequest(UUID id) {
    List<RequestRow> rows =
        jdbc.query(
            "SELECT id, order_number, status, args_hash, summary_json FROM refund_approval_requests WHERE id = ?",
            (rs, i) ->
                new RequestRow(
                    rs.getObject("id", UUID.class),
                    rs.getString("order_number"),
                    rs.getString("status"),
                    rs.getString("args_hash"),
                    rs.getString("summary_json")),
            id);
    return rows.stream().findFirst();
  }

  Optional<TokenRow> findTokenByHash(String tokenHash) {
    List<TokenRow> rows =
        jdbc.query(
            """
            SELECT id, request_id, action, used_at IS NOT NULL AS used
              FROM refund_approval_tokens WHERE token_hash = ?
            """,
            (rs, i) ->
                new TokenRow(
                    rs.getObject("id", UUID.class),
                    rs.getObject("request_id", UUID.class),
                    rs.getString("action"),
                    rs.getBoolean("used")),
            tokenHash);
    return rows.stream().findFirst();
  }

  /** Marca o token como usado só se ainda não foi usado. */
  int markTokenUsed(UUID tokenId) {
    return jdbc.update(
        "UPDATE refund_approval_tokens SET used_at = now() WHERE id = ? AND used_at IS NULL", tokenId);
  }

  /** Aprova só se a solicitação ainda estiver aberta. */
  int markApproved(UUID requestId, String decidedBy) {
    return jdbc.update(
        """
        UPDATE refund_approval_requests
           SET status = 'APPROVED', decided_by = ?, decided_at = now()
         WHERE id = ? AND status IN ('PENDING','NOTIFIED')
        """,
        decidedBy,
        requestId);
  }

  int markRejected(UUID requestId, String decidedBy, String note) {
    return jdbc.update(
        """
        UPDATE refund_approval_requests
           SET status = 'REJECTED', decided_by = ?, decided_at = now(), decision_note = ?
         WHERE id = ? AND status IN ('PENDING','NOTIFIED')
        """,
        decidedBy,
        note,
        requestId);
  }

  record Recipient(String email, long amountCents, String currency) {}

  /** E-mail do cliente e valor da solicitação, para o aviso de recusa. */
  Optional<Recipient> findRecipient(UUID requestId) {
    List<Recipient> rows =
        jdbc.query(
            "SELECT claimant_email, amount_cents, currency FROM refund_approval_requests WHERE id = ?",
            (rs, i) ->
                new Recipient(
                    rs.getString("claimant_email"), rs.getLong("amount_cents"), rs.getString("currency")),
            requestId);
    return rows.stream().findFirst();
  }

  /** Reserva o envio na idempotência. Retorna false se essa chave já tem registro (envio já feito ou em curso). */
  boolean claimSend(String key, String template, String orderRef) {
    return jdbc.update(
            """
            INSERT INTO email_send_idempotency (idempotency_key, status, template, order_ref)
            VALUES (?, 'pending', ?, ?)
            ON CONFLICT (idempotency_key) DO NOTHING
            """,
            key,
            template,
            orderRef)
        == 1;
  }

  /** Fecha o registro do envio com o status final e o resultado (JSON, sem o e-mail do cliente). */
  void finishSend(String key, String status, String resultJson) {
    jdbc.update(
        """
        UPDATE email_send_idempotency
           SET status = ?, result = ?::jsonb, updated_at = now()
         WHERE idempotency_key = ?
        """,
        status,
        resultJson,
        key);
  }

  void event(
      UUID requestId,
      String action,
      String outcome,
      String actor,
      String clientIp,
      String forwardedFor,
      String userAgent,
      String detail) {
    jdbc.update(
        """
        INSERT INTO refund_approval_events
          (request_id, action, outcome, actor, client_ip, forwarded_for, user_agent, detail)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """,
        requestId,
        action,
        outcome,
        actor,
        clientIp,
        forwardedFor,
        truncate(userAgent, 300),
        truncate(detail, 500));
  }

  private static String truncate(String s, int max) {
    if (s == null) {
      return null;
    }
    return s.length() > max ? s.substring(0, max) : s;
  }
}
