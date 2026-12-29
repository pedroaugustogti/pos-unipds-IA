package com.acme.lab.inbox.consumer.reliability;

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/**
 * Separa falha temporária (vale esperar e tentar de novo) de falha permanente (e-mail inexistente,
 * argumento inválido, 400/401/403/404). Percorre a cadeia de causas, porque o Spring AI e o loop de
 * tools costumam embrulhar o erro do SDK.
 */
@Component
public class TransientFailureClassifier {

  /** 408 timeout, 409 conflito transitório, 429 rate limit, 5xx, 529 sobrecarga. */
  private static final Set<Integer> TRANSIENT_STATUS = Set.of(408, 409, 429, 500, 502, 503, 504, 529);

  private static final Duration MAX_RETRY_AFTER = Duration.ofHours(1);

  public Optional<TransientFailure> classify(Throwable error) {
    var seen = java.util.Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
    for (Throwable t = error; t != null && seen.add(t); t = t.getCause()) {
      Optional<TransientFailure> hit = classifyOne(t);
      if (hit.isPresent()) {
        return hit;
      }
    }
    return Optional.empty();
  }

  private Optional<TransientFailure> classifyOne(Throwable t) {
    if (t instanceof AnthropicServiceException service) {
      int status = service.statusCode();
      if (!TRANSIENT_STATUS.contains(status)) {
        return Optional.empty();
      }
      String reason =
          switch (status) {
            case 429 -> "rate_limited";
            case 529 -> "overloaded";
            case 408, 504 -> "timeout";
            default -> "server_error_" + status;
          };
      return Optional.of(new TransientFailure(reason, retryAfter(service)));
    }
    if (t instanceof AnthropicIoException) {
      return Optional.of(TransientFailure.of("io_error"));
    }
    if (t instanceof SocketTimeoutException
        || t instanceof HttpTimeoutException
        || t instanceof TimeoutException) {
      return Optional.of(TransientFailure.of("timeout"));
    }
    return Optional.empty();
  }

  /** {@code retry-after} em segundos inteiros (formato da API Anthropic). Data HTTP é ignorada. */
  static Optional<Duration> retryAfter(AnthropicServiceException service) {
    List<String> values;
    try {
      values = service.headers().values("retry-after");
    } catch (RuntimeException e) {
      return Optional.empty();
    }
    if (values == null) {
      return Optional.empty();
    }
    for (String raw : values) {
      try {
        long seconds = (long) Math.ceil(Double.parseDouble(raw.trim()));
        if (seconds > 0) {
          Duration d = Duration.ofSeconds(seconds);
          return Optional.of(d.compareTo(MAX_RETRY_AFTER) > 0 ? MAX_RETRY_AFTER : d);
        }
      } catch (NumberFormatException ignored) {
        // formato HTTP-date: sem suporte; vale a espera exponencial
      }
    }
    return Optional.empty();
  }
}
