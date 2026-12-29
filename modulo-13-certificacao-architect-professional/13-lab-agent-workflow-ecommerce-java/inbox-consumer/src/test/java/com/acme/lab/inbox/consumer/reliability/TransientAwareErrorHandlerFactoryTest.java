package com.acme.lab.inbox.consumer.reliability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.eq;

import com.acme.lab.inbox.consumer.ConsumeFailureHandler;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.listener.ListenerExecutionFailedException;
import org.springframework.util.backoff.BackOff;

class TransientAwareErrorHandlerFactoryTest {

  private final InboxRateLimitProperties props = InboxRateLimitProperties.defaults();
  private final UUID emailId = UUID.randomUUID();
  private final ConsumerRecord<String, Object> record =
      new ConsumerRecord<>("emails.queue", 0, 42L, emailId.toString(), null);

  private TransientTriageException transientError(Exception original) {
    return new TransientTriageException(
        emailId, 1, new TransientFailure("rate_limited", Optional.of(Duration.ofSeconds(45))), original);
  }

  @Test
  void transientErrorGetsRateLimitBackOffEvenWhenWrappedByTheContainer() {
    Exception wrapped =
        new ListenerExecutionFailedException("listener failed", transientError(new RuntimeException("429")));

    BackOff backOff = TransientAwareErrorHandlerFactory.backOffFor(props, wrapped);

    assertThat(backOff).isInstanceOf(RateLimitBackOff.class);
    // retry-after 45 s vira o piso da 1ª espera (exponencial seria 30 s)
    assertThat(backOff.start().nextBackOff()).isEqualTo(45_000L);
  }

  @Test
  void otherErrorsKeepTheDefaultNoRetryBackOff() {
    assertThat(TransientAwareErrorHandlerFactory.backOffFor(props, new IllegalStateException("boom")))
        .isNull();
  }

  @Test
  void exhaustedTransientErrorGoesToNormalRetryDlqFlowWithOriginalError() {
    ConsumeFailureHandler failureHandler = mock(ConsumeFailureHandler.class);
    Exception original = new RuntimeException("429 rate_limit_error");

    TransientAwareErrorHandlerFactory.recover(
        record, new ListenerExecutionFailedException("x", transientError(original)), failureHandler);

    verify(failureHandler).handle(eq(emailId), eq(1), same(original));
  }

  @Test
  void nonTransientErrorIsOnlyLogged() {
    ConsumeFailureHandler failureHandler = mock(ConsumeFailureHandler.class);

    TransientAwareErrorHandlerFactory.recover(record, new IllegalStateException("boom"), failureHandler);

    verify(failureHandler, never()).handle(any(), anyInt(), any());
  }
}
