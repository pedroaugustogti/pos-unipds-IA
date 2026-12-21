package com.acme.lab.inbox.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Catch-up KV assim que o producer sobe (antes do próximo tick do scheduler). */
@Component
@ConditionalOnProperty(prefix = "acme.inbox", name = "poll-enabled", havingValue = "true")
public class InboxProducerStartupSync {

  private static final Logger log = LoggerFactory.getLogger(InboxProducerStartupSync.class);

  private final SyncAndEnqueueService syncService;

  public InboxProducerStartupSync(SyncAndEnqueueService syncService) {
    this.syncService = syncService;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onReady() {
    try {
      SyncAndEnqueueService.SyncStats stats = syncService.syncOnce();
      log.info(
          "startup_sync inserted={} enqueued={} skipped={}",
          stats.inserted(),
          stats.enqueued(),
          stats.skipped());
    } catch (Exception e) {
      log.error("startup_sync_failed", e);
    }
  }
}