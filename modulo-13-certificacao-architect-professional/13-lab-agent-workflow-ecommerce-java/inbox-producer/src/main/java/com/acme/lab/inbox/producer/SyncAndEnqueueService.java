package com.acme.lab.inbox.producer;

import com.acme.lab.inbox.config.InboxProperties;
import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import com.acme.lab.inbox.producer.kafka.EmailQueueProducer;
import com.acme.lab.inbox.producer.mailbox.FsMailboxSource;
import com.acme.lab.inbox.support.EmlTextExtractor;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Paridade {@code SyncAndEnqueueEmail.mjs}. */
@Service
public class SyncAndEnqueueService {

  private static final Logger log = LoggerFactory.getLogger(SyncAndEnqueueService.class);

  private final InboxProperties properties;
  private final FsMailboxSource mailbox;
  private final InboxEmailRepository emails;
  private final EmailQueueProducer queueProducer;
  private final InboxPipelineEventService events;

  public SyncAndEnqueueService(
      InboxProperties properties,
      FsMailboxSource mailbox,
      InboxEmailRepository emails,
      EmailQueueProducer queueProducer,
      InboxPipelineEventService events) {
    this.properties = properties;
    this.mailbox = mailbox;
    this.emails = emails;
    this.queueProducer = queueProducer;
    this.events = events;
  }

  public record SyncStats(int inserted, int enqueued, int skipped) {}

  @Transactional
  public SyncStats syncOnce() throws Exception {
    Path dir = Path.of(properties.inboxDir());
    List<FsMailboxSource.PendingMessage> pending = mailbox.listPending(dir);
    events.fetchPending(pending.size());
    int inserted = 0;
    int enqueued = 0;
    int skipped = 0;

    for (var msg : pending) {
      InboxEmailEntity email = emails.findBySourceKvId(msg.sourceKvId()).orElse(null);
      boolean newlyInserted = false;
      if (email == null) {
        email = new InboxEmailEntity();
        email.setContent(new String(msg.raw()));
        email.setContentExtract(EmlTextExtractor.extractReadable(email.getContent()));
        email.setSourceKvId(msg.sourceKvId());
        email.setStatus(EmailAttendanceStatus.PENDING);
        email = emails.save(email);
        inserted++;
        newlyInserted = true;
        events.syncItemInserted(email.getId(), msg.sourceKvId());
      } else if (email.isQueued()) {
        skipped++;
        events.syncItemSkipped(email.getId(), msg.sourceKvId(), "already_queued");
        continue;
      }

      queueProducer.publish(email.getId(), msg.sourceKvId());
      emails.markQueued(email.getId());
      events.dbMarkQueued(email.getId(), msg.sourceKvId());
      enqueued++;
      events.syncItemEnqueued(email.getId(), msg.sourceKvId(), msg.subject(), newlyInserted);
      log.info("sync_item_done emailId={} kvId={} subject={}", email.getId(), msg.sourceKvId(), msg.subject());
    }

    for (InboxEmailEntity stale :
        emails.findNotQueuedByStatus(EmailAttendanceStatus.PENDING)) {
      queueProducer.publish(stale.getId(), stale.getSourceKvId());
      emails.markQueued(stale.getId());
      events.dbMarkQueued(stale.getId(), stale.getSourceKvId());
      enqueued++;
      events.reEnqueuePending(stale.getId(), stale.getSourceKvId());
      log.info("re_enqueue_pending emailId={}", stale.getId());
    }

    SyncStats stats = new SyncStats(inserted, enqueued, skipped);
    events.syncBatchDone(stats.inserted(), stats.enqueued(), stats.skipped());
    return stats;
  }
}