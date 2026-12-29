package com.acme.lab.inbox.consumer.kafka;

import com.acme.lab.inbox.consumer.ConsumeFailureHandler;
import com.acme.lab.inbox.consumer.ConsumeTriageService;
import com.acme.lab.inbox.consumer.reliability.TransientFailureClassifier;
import com.acme.lab.inbox.consumer.reliability.TransientTriageException;
import com.acme.lab.inbox.kafka.InboxQueueMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InboxQueueListener {

  private static final Logger log = LoggerFactory.getLogger(InboxQueueListener.class);

  private final ConsumeTriageService triageService;
  private final ConsumeFailureHandler failureHandler;
  private final TransientFailureClassifier classifier;

  public InboxQueueListener(
      ConsumeTriageService triageService,
      ConsumeFailureHandler failureHandler,
      TransientFailureClassifier classifier) {
    this.triageService = triageService;
    this.failureHandler = failureHandler;
    this.classifier = classifier;
  }

  /**
   * Offset commit (RECORD) após retorno sem exceção. Falha permanente → republish/DLQ no handler e
   * ack da mensagem original. Falha temporária (429, 529, timeout) → {@link
   * TransientTriageException}: o error handler espera (30 s, 60 s, 120 s…) e reprocessa o mesmo
   * registro, sem gastar tentativas. Rate limit é global, então esperar no lugar evita que os
   * próximos e-mails da fila batam no mesmo 429.
   */
  @KafkaListener(
      topics = "${acme.inbox.kafka.queue-topic}",
      groupId = "${acme.inbox.kafka.consumer-group-id}",
      containerFactory = "inboxKafkaListenerContainerFactory")
  public void onMessage(InboxQueueMessage message) {
    if (message == null || message.emailId() == null) {
      log.warn("skip_empty_kafka_message");
      return;
    }
    int attempt = message.attemptOrDefault();
    try {
      log.info("kafka_message emailId={} attempt={}", message.emailId(), attempt);
      triageService.processEmailId(message.emailId(), attempt);
    } catch (Exception e) {
      var transientFailure = classifier.classify(e);
      if (transientFailure.isPresent()) {
        throw new TransientTriageException(message.emailId(), attempt, transientFailure.get(), e);
      }
      failureHandler.handle(message.emailId(), attempt, e);
    }
  }
}