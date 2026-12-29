package com.acme.lab.inbox.consumer.reliability;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Espera gradual para falhas temporárias da triagem (rate limit 429, sobrecarga 529, timeout).
 *
 * <p>Espera da tentativa {@code n} (1-based) = {@code initialDelay × multiplier^(n-1)}, limitada a
 * {@code maxDelay}. Com os defaults: 30 s, 60 s, 120 s, 240 s, 480 s, 600 s. {@code maxDelay}
 * precisa ficar abaixo de {@code max.poll.interval.ms} (900 s), porque a espera acontece no thread
 * do consumer.
 */
@ConfigurationProperties(prefix = "acme.inbox.rate-limit")
public record InboxRateLimitProperties(
    Duration initialDelay, double multiplier, Duration maxDelay, int maxAttempts) {

  public InboxRateLimitProperties {
    if (initialDelay == null || initialDelay.isNegative() || initialDelay.isZero()) {
      initialDelay = Duration.ofSeconds(30);
    }
    if (multiplier < 1.0) {
      multiplier = 2.0;
    }
    if (maxDelay == null || maxDelay.compareTo(initialDelay) < 0) {
      maxDelay = Duration.ofMinutes(10);
    }
    if (maxAttempts < 0) {
      maxAttempts = 6;
    }
  }

  public static InboxRateLimitProperties defaults() {
    return new InboxRateLimitProperties(null, 0, null, -1);
  }
}
