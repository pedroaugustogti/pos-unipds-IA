package com.acme.lab.inbox.consumer.reliability;

import com.acme.lab.inbox.consumer.ConsumeFailureHandler;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Optional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.RetryListener;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Error handler do listener da fila:
 *
 * <ul>
 *   <li>{@link TransientTriageException} → espera exponencial ({@link RateLimitBackOff}) e
 *       reprocessa o mesmo registro. Esgotada, o erro original vai para o {@link
 *       ConsumeFailureHandler} (conta 1 tentativa; republish ou DLQ).
 *   <li>Qualquer outra exceção → sem nova tentativa, só log (comportamento anterior).
 * </ul>
 */
public final class TransientAwareErrorHandlerFactory {

  private static final Logger log = LoggerFactory.getLogger(TransientAwareErrorHandlerFactory.class);

  private TransientAwareErrorHandlerFactory() {}

  public static DefaultErrorHandler create(
      InboxRateLimitProperties properties, ConsumeFailureHandler failureHandler) {
    var handler =
        new DefaultErrorHandler(
            (record, ex) -> recover(record, ex, failureHandler), new FixedBackOff(0L, 0L));
    handler.setBackOffFunction((record, ex) -> backOffFor(properties, ex));
    handler.setRetryListeners(retryLogger(properties));
    return handler;
  }

  /** {@code null} = usar o BackOff padrão (sem nova tentativa). */
  static BackOff backOffFor(InboxRateLimitProperties properties, Exception ex) {
    return findTransient(ex)
        .map(t -> (BackOff) new RateLimitBackOff(properties, t.failure().retryAfter()))
        .orElse(null);
  }

  static void recover(ConsumerRecord<?, ?> record, Exception ex, ConsumeFailureHandler failureHandler) {
    Optional<TransientTriageException> transientError = findTransient(ex);
    if (transientError.isPresent()) {
      TransientTriageException t = transientError.get();
      log.warn(
          "triage_transient_exhausted emailId={} reason={} -> retry/dlq",
          t.emailId(),
          t.failure().reason());
      failureHandler.handle(t.emailId(), t.kafkaAttempt(), t.original());
      return;
    }
    log.error(
        "kafka_listener_failed topic={} partition={} offset={} err={}",
        record.topic(),
        record.partition(),
        record.offset(),
        ex.getMessage());
  }

  static RetryListener retryLogger(InboxRateLimitProperties properties) {
    return (record, ex, deliveryAttempt) ->
        findTransient(ex)
            .ifPresent(
                t ->
                    log.warn(
                        "triage_transient_retry emailId={} reason={} deliveryAttempt={} waitMs={}",
                        t.emailId(),
                        t.failure().reason(),
                        deliveryAttempt,
                        RateLimitBackOff.delayFor(
                                properties, deliveryAttempt, t.failure().retryAfter())
                            .toMillis()));
  }

  static Optional<TransientTriageException> findTransient(Throwable ex) {
    var seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
    for (Throwable t = ex; t != null && seen.add(t); t = t.getCause()) {
      if (t instanceof TransientTriageException transientError) {
        return Optional.of(transientError);
      }
    }
    return Optional.empty();
  }
}
