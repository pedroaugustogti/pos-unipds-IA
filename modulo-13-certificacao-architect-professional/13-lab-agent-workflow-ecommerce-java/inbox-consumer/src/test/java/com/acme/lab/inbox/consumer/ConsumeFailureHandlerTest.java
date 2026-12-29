package com.acme.lab.inbox.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.consumer.kafka.InboxQueueOperations;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConsumeFailureHandlerTest {

  private final UUID emailId = UUID.randomUUID();
  private InboxEmailRepository emails;
  private InboxQueueOperations queueOps;
  private ConsumeFailureHandler handler;

  @BeforeEach
  void setUp() {
    InboxProperties properties = mock(InboxProperties.class);
    when(properties.maxRetries()).thenReturn(3);
    emails = mock(InboxEmailRepository.class);
    queueOps = mock(InboxQueueOperations.class);
    handler =
        new ConsumeFailureHandler(
            properties,
            emails,
            queueOps,
            mock(InboxPipelineEventService.class),
            mock(EmailAttendanceCoordinator.class));
    when(emails.findById(emailId)).thenReturn(Optional.empty());
  }

  @Test
  void retriesSoFar_uses_kafka_attempt_when_row_is_missing() {
    assertThat(ConsumeFailureHandler.retriesSoFar(null, 4)).isEqualTo(4);
    assertThat(ConsumeFailureHandler.retriesSoFar(2, 9)).isEqualTo(2);
    assertThat(ConsumeFailureHandler.retriesSoFar(null, 0)).isZero();
  }

  /** E2E 10002: "email not found" ficava com retries=0 para sempre e republicava sem fim. */
  @Test
  void missing_email_is_republished_until_limit_then_goes_to_dlq() {
    var error = new IllegalStateException("email not found");

    handler.handle(emailId, 3, error);
    verify(queueOps).republish(emailId, 4);
    verify(queueOps, never()).publishDlq(any(), anyString(), anyInt());

    handler.handle(emailId, 4, error);
    verify(queueOps).publishDlq(eq(emailId), eq("email not found"), eq(4));
    verify(queueOps, never()).republish(emailId, 5);
  }
}
