package com.acme.lab.inbox.producer;

import com.acme.lab.inbox.config.InboxJpaConfiguration;
import com.acme.lab.inbox.obs.ObsBootstrapConfiguration;
import com.acme.lab.inbox.producer.http.LabCorporateSsl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication(scanBasePackages = {"com.acme.lab.inbox.producer", "com.acme.lab.inbox.obs"})
@Import({InboxJpaConfiguration.class, ObsBootstrapConfiguration.class})
@EnableTransactionManagement
public class InboxProducerApplication {

  private static final Logger log = LoggerFactory.getLogger(InboxProducerApplication.class);

  static {
    LabCorporateSsl.installDefaultTrustStore();
  }

  public static void main(String[] args) {
    ConfigurableApplicationContext ctx =
        SpringApplication.run(InboxProducerApplication.class, args);
    boolean poll =
        ctx.getEnvironment().getProperty("acme.inbox.poll-enabled", Boolean.class, true);
    if (!poll) {
      log.warn(
          "Encerrando: acme.inbox.poll-enabled=false (ACME_INBOX_POLL_ENABLED=false ou --sync só).");
      System.exit(SpringApplication.exit(ctx));
    }
  }
}