package com.acme.lab.inbox.consumer.kafka;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.kafka.autoconfigure.KafkaConfigBuilder;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import com.acme.lab.inbox.kafka.InboxQueueMessage;

@Configuration
public class InboxKafkaProducerConfig {

  @Bean
  ProducerFactory<String, InboxQueueMessage> inboxProducerFactory(KafkaProperties kafkaProperties) {
    var props = KafkaConfigBuilder.of(kafkaProperties).producer().build();
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
    return new DefaultKafkaProducerFactory<>(props);
  }

  @Bean
  KafkaTemplate<String, InboxQueueMessage> inboxKafkaTemplate(
      ProducerFactory<String, InboxQueueMessage> inboxProducerFactory) {
    return new KafkaTemplate<>(inboxProducerFactory);
  }

  @Bean
  ProducerFactory<String, InboxQueueDlqMessage> inboxDlqProducerFactory(
      KafkaProperties kafkaProperties) {
    var props = KafkaConfigBuilder.of(kafkaProperties).producer().build();
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
    return new DefaultKafkaProducerFactory<>(props);
  }

  @Bean
  KafkaTemplate<String, InboxQueueDlqMessage> inboxDlqKafkaTemplate(
      ProducerFactory<String, InboxQueueDlqMessage> inboxDlqProducerFactory) {
    return new KafkaTemplate<>(inboxDlqProducerFactory);
  }
}