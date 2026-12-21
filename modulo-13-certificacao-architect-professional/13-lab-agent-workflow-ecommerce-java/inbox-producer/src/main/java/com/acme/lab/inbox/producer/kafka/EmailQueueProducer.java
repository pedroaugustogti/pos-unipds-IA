package com.acme.lab.inbox.producer.kafka;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.kafka.InboxQueueMessage;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class EmailQueueProducer {

  private static final long SEND_TIMEOUT_SECONDS = 30;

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
    try {
      kafkaTemplate
          .send(topic, emailId.toString(), new InboxQueueMessage(emailId, null))
          .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("kafka publish interrupted emailId=" + emailId, e);
    } catch (TimeoutException e) {
      throw new IllegalStateException("kafka publish timeout emailId=" + emailId, e);
    } catch (java.util.concurrent.ExecutionException e) {
      throw new IllegalStateException("kafka publish failed emailId=" + emailId, e.getCause());
    }
    events.kafkaPublish(emailId);
  }
}