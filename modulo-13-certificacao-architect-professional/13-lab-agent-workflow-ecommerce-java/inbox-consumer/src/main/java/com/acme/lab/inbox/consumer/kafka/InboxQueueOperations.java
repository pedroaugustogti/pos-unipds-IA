package com.acme.lab.inbox.consumer.kafka;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.kafka.InboxQueueMessage;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class InboxQueueOperations {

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
    queueTemplate.send(record);
  }

  public void publishDlq(UUID emailId, String error, int retries) {
    String topic = properties.kafka().dlqTopic();
    dlqTemplate.send(topic, emailId.toString(), new InboxQueueDlqMessage(emailId, error, retries));
  }
}