package com.acme.lab.inbox.consumer;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Integração Kafka + Postgres via Testcontainers (habilitar quando Docker disponível). */
@SpringBootTest
@Disabled("Testcontainers inbox pipeline — executar localmente com Docker")
class InboxConsumerIT {

  @Test
  void contextLoads() {}
}