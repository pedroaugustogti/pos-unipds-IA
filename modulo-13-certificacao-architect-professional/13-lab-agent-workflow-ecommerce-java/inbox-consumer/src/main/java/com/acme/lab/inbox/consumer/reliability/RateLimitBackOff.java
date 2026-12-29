package com.acme.lab.inbox.consumer.reliability;

import java.time.Duration;
import java.util.Optional;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;

/**
 * Espera exponencial para falha temporária: 30 s, 60 s, 120 s… até {@code maxDelay}, no máximo
 * {@code maxAttempts} novas tentativas. Se a API pediu {@code retry-after} maior, ele vira o piso
 * (também limitado a {@code maxDelay}, para não estourar o {@code max.poll.interval.ms}).
 */
public final class RateLimitBackOff implements BackOff {

  private final InboxRateLimitProperties properties;
  private final Optional<Duration> retryAfter;

  public RateLimitBackOff(InboxRateLimitProperties properties, Optional<Duration> retryAfter) {
    this.properties = properties;
    this.retryAfter = retryAfter == null ? Optional.empty() : retryAfter;
  }

  /** Espera antes da nova tentativa {@code attempt} (1-based). */
  public static Duration delayFor(
      InboxRateLimitProperties properties, int attempt, Optional<Duration> retryAfter) {
    long initial = properties.initialDelay().toMillis();
    long max = properties.maxDelay().toMillis();
    double raw = initial * Math.pow(properties.multiplier(), Math.max(attempt - 1, 0));
    long expo = raw >= max ? max : (long) raw;
    long floor = retryAfter.map(Duration::toMillis).orElse(0L);
    return Duration.ofMillis(Math.min(Math.max(expo, floor), max));
  }

  @Override
  public BackOffExecution start() {
    return new BackOffExecution() {
      private int attempt;

      @Override
      public long nextBackOff() {
        attempt++;
        if (attempt > properties.maxAttempts()) {
          return STOP;
        }
        return delayFor(properties, attempt, retryAfter).toMillis();
      }

      @Override
      public String toString() {
        return "RateLimitBackOff{attempt=" + attempt + ", max=" + properties.maxAttempts() + "}";
      }
    };
  }
}
