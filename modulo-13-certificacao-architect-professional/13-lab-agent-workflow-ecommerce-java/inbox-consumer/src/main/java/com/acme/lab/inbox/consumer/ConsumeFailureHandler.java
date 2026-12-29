package com.acme.lab.inbox.consumer;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.consumer.kafka.InboxQueueOperations;
import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsumeFailureHandler {

  private static final Logger log = LoggerFactory.getLogger(ConsumeFailureHandler.class);

  private final InboxProperties properties;
  private final InboxEmailRepository emails;
  private final InboxQueueOperations queueOps;
  private final InboxPipelineEventService events;
  private final EmailAttendanceCoordinator attendance;

  public ConsumeFailureHandler(
      InboxProperties properties,
      InboxEmailRepository emails,
      InboxQueueOperations queueOps,
      InboxPipelineEventService events,
      EmailAttendanceCoordinator attendance) {
    this.properties = properties;
    this.emails = emails;
    this.queueOps = queueOps;
    this.events = events;
    this.attendance = attendance;
  }

  @Transactional
  public void handle(UUID emailId, int kafkaAttempt, Exception error) {
    emails.incrementRetry(emailId);
    var email = emails.findById(emailId).orElse(null);
    int retries = retriesSoFar(email != null ? email.getRetryCount() : null, kafkaAttempt);
    String errMsg = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();

    events.consumeError(emailId, retries, kafkaAttempt, errMsg);

    if (retries > properties.maxRetries()) {
      queueOps.publishDlq(emailId, errMsg, retries);
      events.dlqPublish(emailId, retries);
      EmailAttendanceStatus current =
          email != null ? email.getStatus() : EmailAttendanceStatus.IN_PROCESS;
      attendance.markRetriesExhausted(emailId, current);
      log.warn("email_to_dlq emailId={} retries={} err={}", emailId, retries, errMsg);
    } else {
      int nextAttempt = kafkaAttempt > 0 ? kafkaAttempt + 1 : retries + 1;
      queueOps.republish(emailId, nextAttempt);
      events.retry(emailId, retries, nextAttempt);
      log.warn("email_retry emailId={} retries={} err={}", emailId, retries, errMsg);
    }
  }

  /**
   * Tentativas já feitas. Sem linha no banco (ex.: "email not found") o {@code retry_count} não
   * existe; a contagem vem da tentativa carregada na mensagem Kafka, senão o limite nunca dispara.
   */
  static int retriesSoFar(Integer dbRetryCount, int kafkaAttempt) {
    int fromKafka = Math.max(kafkaAttempt, 0);
    return dbRetryCount != null ? Math.max(dbRetryCount, 0) : fromKafka;
  }
}