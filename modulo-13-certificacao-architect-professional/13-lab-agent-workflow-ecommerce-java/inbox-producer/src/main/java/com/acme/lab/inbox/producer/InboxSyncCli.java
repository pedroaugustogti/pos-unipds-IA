package com.acme.lab.inbox.producer;

import com.acme.lab.inbox.config.InboxProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class InboxSyncCli implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(InboxSyncCli.class);

  private final SyncAndEnqueueService syncService;
  private final InboxProperties inboxProperties;

  public InboxSyncCli(SyncAndEnqueueService syncService, InboxProperties inboxProperties) {
    this.syncService = syncService;
    this.inboxProperties = inboxProperties;
  }

  @Override
  public void run(String... args) throws Exception {
    boolean sync = false;
    for (String arg : args) {
      if ("--sync".equals(arg) || "--inbox-sync".equals(arg)) {
        sync = true;
      }
    }
    if (!sync) {
      if (!inboxProperties.pollEnabled()) {
        log.info(
            "Use --sync (uma vez); loop KV é o default (ACME_INBOX_POLL_ENABLED / -DACME_INBOX_POLL_ENABLED=false para sair).");
      }
      return;
    }
    var stats = syncService.syncOnce();
    log.info(
        "sync_done inserted={} enqueued={} skipped={}",
        stats.inserted(),
        stats.enqueued(),
        stats.skipped());
  }
}