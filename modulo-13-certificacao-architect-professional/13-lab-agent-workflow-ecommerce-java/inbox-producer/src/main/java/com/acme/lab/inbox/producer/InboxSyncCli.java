package com.acme.lab.inbox.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class InboxSyncCli implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(InboxSyncCli.class);

  private final SyncAndEnqueueService syncService;

  public InboxSyncCli(SyncAndEnqueueService syncService) {
    this.syncService = syncService;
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
      log.info("Passe --sync para varrer a caixa e publicar em Kafka.");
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