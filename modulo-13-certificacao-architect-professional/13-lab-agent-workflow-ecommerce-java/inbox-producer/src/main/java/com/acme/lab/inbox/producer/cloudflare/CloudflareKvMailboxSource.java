package com.acme.lab.inbox.producer.cloudflare;

import com.acme.lab.inbox.producer.cloudflare.CloudflareKvClient.InboxKvMessage;
import com.acme.lab.inbox.producer.mailbox.MailboxSource;
import com.acme.lab.inbox.producer.mailbox.PendingMailboxMessage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Entrada do producer: {@link #listPending()} → {@link CloudflareKvClient#listPendingKvIds()}
 * (primeiro HTTP em {@link CloudflareKvClient}).
 */
@Component
@ConditionalOnProperty(
    prefix = "acme.inbox",
    name = "mailbox-source",
    havingValue = "cloudflare-kv",
    matchIfMissing = true)
public class CloudflareKvMailboxSource implements MailboxSource {

  private static final Logger log = LoggerFactory.getLogger(CloudflareKvMailboxSource.class);

  private final CloudflareKvClient kv;

  public CloudflareKvMailboxSource(CloudflareKvClient kv) {
    this.kv = kv;
  }

  @Override
  public List<PendingMailboxMessage> listPending() throws IOException {
    List<String> ids = kv.listMailboxKvIds();
    if (ids.isEmpty()) {
      return List.of();
    }
    List<PendingMailboxMessage> out = new ArrayList<>(ids.size());
    for (String kvId : ids) {
      try {
        InboxKvMessage msg = kv.fetchMessage(kvId);
        log.debug("kv_message kvId={} to={} subject={}", kvId, msg.to(), msg.subject());
        out.add(new PendingMailboxMessage(kvId, msg.subject(), msg.raw()));
      } catch (CloudflareKvClient.CloudflareKvNotFoundException e) {
        log.warn("kv_message_skip kvId={} reason=not_found", kvId);
      } catch (IOException e) {
        log.warn("kv_message_skip kvId={} reason={}", kvId, e.getMessage());
      }
    }
    return List.copyOf(out);
  }
}