package com.acme.lab.inbox.producer.cloudflare;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBean(CloudflareKvClient.class)
public class CloudflareKvConsumeAck {

  private static final Logger log = LoggerFactory.getLogger(CloudflareKvConsumeAck.class);

  private final CloudflareKvClient kv;

  public CloudflareKvConsumeAck(CloudflareKvClient kv) {
    this.kv = kv;
  }

  public void ackConsumed(String kvId) {
    if (kvId == null || kvId.isBlank()) {
      return;
    }
    try {
      kv.ackConsumed(kvId);
    } catch (IOException e) {
      log.warn("kv_ack_failed kvId={} err={}", kvId, e.getMessage());
    }
  }
}