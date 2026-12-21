package com.acme.lab.inbox.consumer.kafka;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.kafka.InboxQueueMessage;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class InboxQueueOperations {

  private static final long SEND_TIMEOUT_SECONDS = 30;

  private final KafkaTemplate<String, InboxQueueMessage> queueTemplate;
  private final KafkaTemplate<String, InboxQueueDlqMessage> dlqTemplate;
  private final InboxProperties properties;

  public InboxQueueOperations(
      KafkaTemplate<String, InboxQueueMessage> queueTemplate,
      KafkaTemplate<String, InboxQueueDlqMessage> dlqTemplate,
      InboxProperties properties) {
    this.queueTemplate = queueTemplate;
    this.dlqTemplate = dlqTemplate;
    this.properties = properties;
  }

  public void republish(UUID emailId, int attempt) {
    String topic = properties.kafka().queueTopic();
    var message = new InboxQueueMessage(emailId, attempt);
    var record =
        new ProducerRecord<>(topic, emailId.toString(), message);
    record
        .headers()
        .add(new RecordHeader("correlationId", emailId.toString().getBytes()))
        .add(new RecordHeader("attempt", String.valueOf(attempt).getBytes()));
    awaitSend(queueTemplate.send(record), "republish emailId=" + emailId);
  }

  public void publishDlq(UUID emailId, String error, int retries) {
    String topic = properties.kafka().dlqTopic();
    awaitSend(
        dlqTemplate.send(topic, emailId.toString(), new InboxQueueDlqMessage(emailId, error, retries)),
        "dlq emailId=" + emailId);
  }

  private static void awaitSend(
      java.util.concurrent.CompletableFuture<?> future, String context) {
    try {
      future.get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(context + " interrupted", e);
    } catch (TimeoutException e) {
      throw new IllegalStateException(context + " timeout", e);
    } catch (java.util.concurrent.ExecutionException e) {
      throw new IllegalStateException(context + " failed", e.getCause());
    }
  }
}