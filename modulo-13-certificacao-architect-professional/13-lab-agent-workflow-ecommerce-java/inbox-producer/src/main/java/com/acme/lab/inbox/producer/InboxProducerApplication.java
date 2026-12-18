package com.acme.lab.inbox.producer;

import com.acme.lab.inbox.config.InboxJpaConfiguration;
import com.acme.lab.inbox.obs.ObsBootstrapConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication(scanBasePackages = {"com.acme.lab.inbox.producer", "com.acme.lab.inbox.obs"})
@Import({InboxJpaConfiguration.class, ObsBootstrapConfiguration.class})
@EnableTransactionManagement
public class InboxProducerApplication {

  public static void main(String[] args) {
    int code = SpringApplication.exit(SpringApplication.run(InboxProducerApplication.class, args));
    System.exit(code);
  }
}