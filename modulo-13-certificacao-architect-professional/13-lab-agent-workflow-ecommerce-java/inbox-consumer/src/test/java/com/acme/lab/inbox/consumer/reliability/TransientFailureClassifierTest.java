package com.acme.lab.inbox.consumer.reliability;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import com.anthropic.errors.BadRequestException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.RateLimitException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TransientFailureClassifierTest {

  private final TransientFailureClassifier classifier = new TransientFailureClassifier();

  private static Headers headers(String retryAfter) {
    var b = Headers.builder();
    if (retryAfter != null) {
      b.put("retry-after", retryAfter);
    }
    return b.build();
  }

  @Test
  void rateLimitWrappedBySpringAiIsTransientWithRetryAfter() {
    RateLimitException rateLimit =
        RateLimitException.builder().headers(headers("45")).body(JsonValue.from(Map.of())).build();
    Exception wrapped = new IllegalStateException("chat call failed", new RuntimeException(rateLimit));

    Optional<TransientFailure> result = classifier.classify(wrapped);

    assertThat(result).isPresent();
    assertThat(result.get().reason()).isEqualTo("rate_limited");
    assertThat(result.get().retryAfter()).contains(Duration.ofSeconds(45));
  }

  @Test
  void overloadedIsTransientWithoutRetryAfter() {
    OverloadedException overloaded =
        OverloadedException.builder().headers(headers(null)).body(JsonValue.from(Map.of())).build();

    Optional<TransientFailure> result = classifier.classify(overloaded);

    assertThat(result).isPresent();
    assertThat(result.get().retryAfter()).isEmpty();
  }

  @Test
  void timeoutIsTransient() {
    assertThat(classifier.classify(new RuntimeException(new SocketTimeoutException("read timed out"))))
        .map(TransientFailure::reason)
        .contains("timeout");
  }

  @Test
  void permanentFailuresAreNotTransient() {
    BadRequestException badRequest =
        BadRequestException.builder().headers(headers(null)).body(JsonValue.from(Map.of())).build();

    assertThat(classifier.classify(badRequest)).isEmpty();
    // caso real do E2E: e-mail ainda não gravado → fluxo normal de retry/DLQ
    assertThat(classifier.classify(new IllegalStateException("email not found"))).isEmpty();
  }
}
