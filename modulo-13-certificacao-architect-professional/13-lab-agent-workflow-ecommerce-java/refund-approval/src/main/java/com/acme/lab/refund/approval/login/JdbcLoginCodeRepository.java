package com.acme.lab.refund.approval.login;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Tabela {@code approval_login_codes} (script {@code infra/db/init/020_approval_login_code.sql}). */
final class JdbcLoginCodeRepository implements LoginCodeRepository {

  private final JdbcTemplate jdbc;

  JdbcLoginCodeRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public long countSentSince(Instant since) {
    Long count =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM approval_login_codes WHERE created_at > ?", Long.class, ts(since));
    return count == null ? 0 : count;
  }

  @Override
  public void invalidateActive(Instant now) {
    jdbc.update(
        "UPDATE approval_login_codes SET used_at = ? WHERE used_at IS NULL AND expires_at > ?",
        ts(now),
        ts(now));
  }

  @Override
  public void insert(UUID id, String codeHash, Instant createdAt, Instant expiresAt) {
    jdbc.update(
        "INSERT INTO approval_login_codes (id, code_hash, attempts, created_at, expires_at)"
            + " VALUES (?, ?, 0, ?, ?)",
        id,
        codeHash,
        ts(createdAt),
        ts(expiresAt));
  }

  @Override
  public Optional<StoredCode> findLatestActive(Instant now) {
    List<StoredCode> rows =
        jdbc.query(
            "SELECT id, code_hash, attempts FROM approval_login_codes"
                + " WHERE used_at IS NULL AND expires_at > ? ORDER BY created_at DESC LIMIT 1",
            (rs, n) -> new StoredCode(rs.getObject("id", UUID.class), rs.getString("code_hash"), rs.getInt("attempts")),
            ts(now));
    return rows.stream().findFirst();
  }

  @Override
  public OptionalInt incrementAttempts(UUID id) {
    List<Integer> rows =
        jdbc.query(
            "UPDATE approval_login_codes SET attempts = attempts + 1"
                + " WHERE id = ? AND used_at IS NULL RETURNING attempts",
            (rs, n) -> rs.getInt(1),
            id);
    return rows.isEmpty() ? OptionalInt.empty() : OptionalInt.of(rows.get(0));
  }

  @Override
  public boolean markUsed(UUID id, Instant now) {
    return jdbc.update("UPDATE approval_login_codes SET used_at = ? WHERE id = ? AND used_at IS NULL", ts(now), id)
        == 1;
  }

  @Override
  public void delete(UUID id) {
    jdbc.update("DELETE FROM approval_login_codes WHERE id = ?", id);
  }

  private static Timestamp ts(Instant instant) {
    return Timestamp.from(instant);
  }
}
