package com.acme.lab.inbox.consumer.reliability;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.util.backoff.BackOffExecution;

class RateLimitBackOffTest {

  private final InboxRateLimitProperties defaults = InboxRateLimitProperties.defaults();

  @Test
  void defaultsDoubleFrom30sUpTo10minThenStop() {
    BackOffExecution exec = new RateLimitBackOff(defaults, Optional.empty()).start();
    List<Long> waits = new ArrayList<>();
    for (int i = 0; i < 7; i++) {
      waits.add(exec.nextBackOff());
    }
    assertThat(waits)
        .containsExactly(30_000L, 60_000L, 120_000L, 240_000L, 480_000L, 600_000L, BackOffExecution.STOP);
  }

  @Test
  void retryAfterIsTheFloorButCappedAtMaxDelay() {
    assertThat(RateLimitBackOff.delayFor(defaults, 1, Optional.of(Duration.ofSeconds(45))))
        .isEqualTo(Duration.ofSeconds(45));
    // exponencial já maior que o retry-after: vale a exponencial
    assertThat(RateLimitBackOff.delayFor(defaults, 3, Optional.of(Duration.ofSeconds(45))))
        .isEqualTo(Duration.ofSeconds(120));
    // retry-after acima do teto não estoura o max.poll.interval
    assertThat(RateLimitBackOff.delayFor(defaults, 1, Optional.of(Duration.ofMinutes(30))))
        .isEqualTo(Duration.ofMinutes(10));
  }

  @Test
  void customConfigIsHonoured() {
    var props = new InboxRateLimitProperties(Duration.ofSeconds(5), 3.0, Duration.ofSeconds(40), 2);
    BackOffExecution exec = new RateLimitBackOff(props, Optional.empty()).start();
    assertThat(exec.nextBackOff()).isEqualTo(5_000L);
    assertThat(exec.nextBackOff()).isEqualTo(15_000L);
    assertThat(exec.nextBackOff()).isEqualTo(BackOffExecution.STOP);
  }

  @Test
  void invalidValuesFallBackToDefaults() {
    var props = new InboxRateLimitProperties(Duration.ZERO, 0.5, Duration.ofSeconds(1), -3);
    assertThat(props.initialDelay()).isEqualTo(Duration.ofSeconds(30));
    assertThat(props.multiplier()).isEqualTo(2.0);
    assertThat(props.maxDelay()).isEqualTo(Duration.ofMinutes(10));
    assertThat(props.maxAttempts()).isEqualTo(6);
  }
}
