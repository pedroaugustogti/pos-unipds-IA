package com.acme.lab.refund.approval.login;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** Persistência dos códigos de login (porta). A implementação JDBC fica em {@link JdbcLoginCodeRepository}. */
interface LoginCodeRepository {

  /** Código guardado ainda utilizável: id, hash e erros já contados. */
  record StoredCode(UUID id, String codeHash, int attempts) {}

  /** Quantos códigos foram gerados desde {@code since} (inclui os já invalidados), para o limite de envio. */
  long countSentSince(Instant since);

  /** Marca como usados todos os códigos ainda válidos. Um pedido novo substitui o anterior. */
  void invalidateActive(Instant now);

  void insert(UUID id, String codeHash, Instant createdAt, Instant expiresAt);

  /** O código válido mais recente (não usado, não expirado). */
  Optional<StoredCode> findLatestActive(Instant now);

  /** Soma um erro e devolve o total, ou vazio se o código já não está ativo. */
  OptionalInt incrementAttempts(UUID id);

  /** Marca como usado. Retorna {@code false} se outra requisição já o consumiu. */
  boolean markUsed(UUID id, Instant now);

  /** Remove um código cujo envio falhou, para ele não ficar válido sem ter chegado ao aprovador. */
  void delete(UUID id);
}
