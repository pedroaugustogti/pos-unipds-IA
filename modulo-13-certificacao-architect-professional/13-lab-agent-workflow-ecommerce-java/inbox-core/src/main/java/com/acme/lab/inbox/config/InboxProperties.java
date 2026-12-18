package com.acme.lab.inbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acme.inbox")
public record InboxProperties(
    String inboxDir,
    Kafka kafka,
    int maxRetries,
  /** {@code lead} = CaseRunner (Spring AI); {@code stub} = triagem local sem LLM. */
    String triageMode) {

  public boolean leadTriage() {
    return triageMode == null || triageMode.isBlank() || "lead".equalsIgnoreCase(triageMode);
  }

  public boolean routerTriage() {
    return "router".equalsIgnoreCase(triageMode);
  }

  public boolean stubTriage() {
    return "stub".equalsIgnoreCase(triageMode);
  }

  public record Kafka(String queueTopic, String dlqTopic, String producerClientId, String consumerGroupId) {}
}