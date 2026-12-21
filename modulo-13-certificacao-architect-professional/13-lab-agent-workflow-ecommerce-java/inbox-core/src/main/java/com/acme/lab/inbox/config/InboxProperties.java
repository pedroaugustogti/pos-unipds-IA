package com.acme.lab.inbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acme.inbox")
public record InboxProperties(
    String inboxDir,
    /** {@code cloudflare-kv} = API KV (suporte@ via Worker); {@code fs} = {@code data/inbox/*.eml}. */
    String mailboxSource,
    /** Conta/KV/acceptTo — ver {@code acme-inbox-defaults.yml}. */
    InboxPollConfig poll,
    /** Loop contínuo (paridade PM2 {@code lab-inbox-poll}); senão só {@code --sync}. */
    boolean pollEnabled,
    /** 0 = usar {@code poll.intervalSeconds} do inbox-poll.json. */
    int pollIntervalSeconds,
    /** Fallback quando JSON/env acima não definem intervalo ({@code ACME_INBOX_POLL_DEFAULT_SECONDS}). */
    int pollDefaultIntervalSeconds,
    Kafka kafka,
    int maxRetries,
  /** {@code lead} = CaseRunner (Spring AI); {@code stub} = triagem local sem LLM. */
    String triageMode) {

  public boolean fsMailbox() {
    return "fs".equalsIgnoreCase(mailboxSource);
  }

  public boolean cloudflareKvMailbox() {
    return mailboxSource == null
        || mailboxSource.isBlank()
        || "cloudflare-kv".equalsIgnoreCase(mailboxSource);
  }

  public boolean leadTriage() {
    return triageMode == null || triageMode.isBlank() || "lead".equalsIgnoreCase(triageMode);
  }

  public boolean routerTriage() {
    return "router".equalsIgnoreCase(triageMode);
  }

  public boolean stubTriage() {
    return "stub".equalsIgnoreCase(triageMode);
  }

  public InboxPollConfig requirePoll() {
    if (poll == null) {
      throw new IllegalStateException("acme.inbox.poll é obrigatório para cloudflare-kv");
    }
    return poll;
  }

  public record Kafka(String queueTopic, String dlqTopic, String producerClientId, String consumerGroupId) {}
}