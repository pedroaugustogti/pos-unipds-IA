package com.acme.lab.inbox.consumer.kafka;

import com.acme.lab.inbox.consumer.ConsumeFailureHandler;
import com.acme.lab.inbox.consumer.ConsumeTriageService;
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

  public InboxQueueListener(
      ConsumeTriageService triageService, ConsumeFailureHandler failureHandler) {
    this.triageService = triageService;
    this.failureHandler = failureHandler;
  }

  /**
   * Offset commit (RECORD) após retorno sem exceção. Falha de triage → republish no handler e ack
   * da mensagem original (contrato Kafka estável).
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
      failureHandler.handle(message.emailId(), attempt, e);
    }
  }
}