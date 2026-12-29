package com.acme.lab.inbox.consumer.reliability;

import java.time.Duration;
import java.util.Optional;

/**
 * Falha que tende a passar sozinha (rate limit, sobrecarga, timeout).
 *
 * @param reason rótulo curto para log ({@code rate_limited}, {@code overloaded}, {@code timeout}…)
 * @param retryAfter espera pedida pela API no cabeçalho {@code retry-after}, se houver
 */
public record TransientFailure(String reason, Optional<Duration> retryAfter) {

  public TransientFailure {
    retryAfter = retryAfter == null ? Optional.empty() : retryAfter;
  }

  static TransientFailure of(String reason) {
    return new TransientFailure(reason, Optional.empty());
  }
}
