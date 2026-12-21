package com.acme.lab.inbox.consumer.kafka;

import com.acme.lab.inbox.kafka.InboxQueueMessage;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.boot.kafka.autoconfigure.KafkaConfigBuilder;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class InboxKafkaConsumerConfig {

  private static final Logger log = LoggerFactory.getLogger(InboxKafkaConsumerConfig.class);

  @Bean
  ConsumerFactory<String, InboxQueueMessage> inboxConsumerFactory(KafkaProperties kafkaProperties) {
    Map<String, Object> props = new HashMap<>(KafkaConfigBuilder.of(kafkaProperties).consumer().build());
    props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JacksonJsonDeserializer.class);
    props.put(JacksonJsonDeserializer.TRUSTED_PACKAGES, "com.acme.lab.inbox.kafka");
    props.put(JacksonJsonDeserializer.VALUE_DEFAULT_TYPE, InboxQueueMessage.class.getName());
    return new DefaultKafkaConsumerFactory<>(props);
  }

  @Bean
  ConcurrentKafkaListenerContainerFactory<String, InboxQueueMessage>
      inboxKafkaListenerContainerFactory(
          ConsumerFactory<String, InboxQueueMessage> inboxConsumerFactory) {
    var factory = new ConcurrentKafkaListenerContainerFactory<String, InboxQueueMessage>();
    factory.setConsumerFactory(inboxConsumerFactory);
    factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
    factory.setCommonErrorHandler(
        new DefaultErrorHandler(
            (record, ex) ->
                log.error(
                    "kafka_listener_failed topic={} partition={} offset={} err={}",
                    record.topic(),
                    record.partition(),
                    record.offset(),
                    ex.getMessage()),
            new FixedBackOff(0L, 0L)));
    return factory;
  }
}