package com.acme.lab.inbox.producer.kafka;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.kafka.InboxQueueMessage;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import java.util.UUID;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class EmailQueueProducer {

  private final KafkaTemplate<String, InboxQueueMessage> kafkaTemplate;
  private final InboxProperties properties;
  private final InboxPipelineEventService events;

  public EmailQueueProducer(
      KafkaTemplate<String, InboxQueueMessage> kafkaTemplate,
      InboxProperties properties,
      InboxPipelineEventService events) {
    this.kafkaTemplate = kafkaTemplate;
    this.properties = properties;
    this.events = events;
  }

  public void publish(UUID emailId, String sourceKvId) {
    String topic = properties.kafka().queueTopic();
    kafkaTemplate.send(topic, emailId.toString(), new InboxQueueMessage(emailId, null));
    events.kafkaPublish(emailId);
  }
}