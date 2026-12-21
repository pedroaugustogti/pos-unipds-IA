package com.acme.lab.inbox.producer.cloudflare;

import com.acme.lab.inbox.config.InboxProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    prefix = "acme.inbox",
    name = "mailbox-source",
    havingValue = "cloudflare-kv",
    matchIfMissing = true)
public class InboxPollConfigLoader {

  private final InboxProperties properties;
  private final ObjectMapper objectMapper;
  private volatile InboxPollConfig cached;

  public InboxPollConfigLoader(InboxProperties properties, ObjectMapper objectMapper) {
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  public InboxPollConfig load() throws IOException {
    InboxPollConfig local = cached;
    if (local != null) {
      return local;
    }
    synchronized (this) {
      if (cached != null) {
        return cached;
      }
      String rel = properties.inboxPollConfig();
      if (rel == null || rel.isBlank()) {
        throw new IllegalStateException("acme.inbox.inbox-poll-config é obrigatório para cloudflare-kv");
      }
      Path path = Path.of(rel).toAbsolutePath().normalize();
      if (!Files.isRegularFile(path)) {
        throw new IllegalStateException("inbox-poll.json não encontrado: " + path);
      }
      cached = objectMapper.readValue(Files.readString(path), InboxPollConfig.class);
      return cached;
    }
  }
}