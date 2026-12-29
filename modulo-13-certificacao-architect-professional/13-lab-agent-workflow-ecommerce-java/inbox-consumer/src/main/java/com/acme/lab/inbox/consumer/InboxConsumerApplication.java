package com.acme.lab.inbox.consumer;

import com.acme.lab.email.delivery.EmailDeliveryConfiguration;
import com.acme.lab.inbox.config.InboxJpaConfiguration;
import com.acme.lab.inbox.consumer.config.InboxCaseflowConfiguration;
import com.acme.lab.inbox.obs.ObsBootstrapConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication(scanBasePackages = {"com.acme.lab.inbox.consumer", "com.acme.lab.inbox.obs"})
@Import({
  InboxJpaConfiguration.class,
  InboxCaseflowConfiguration.class,
  ObsBootstrapConfiguration.class,
  EmailDeliveryConfiguration.class
})
@EnableKafka
@EnableTransactionManagement
public class InboxConsumerApplication {

  public static void main(String[] args) {
    SpringApplication.run(InboxConsumerApplication.class, args);
  }
}