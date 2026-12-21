package com.acme.lab.inbox.producer;

import com.acme.lab.inbox.domain.EmailAttendanceStatus;
import com.acme.lab.inbox.obs.InboxPipelineEventService;
import com.acme.lab.inbox.persistence.InboxEmailRepository;
import com.acme.lab.inbox.persistence.entity.InboxEmailEntity;
import com.acme.lab.inbox.producer.cloudflare.CloudflareKvConsumeAck;
import com.acme.lab.inbox.producer.kafka.EmailQueueProducer;
import com.acme.lab.inbox.producer.mailbox.MailboxSource;
import com.acme.lab.inbox.producer.mailbox.PendingMailboxMessage;
import com.acme.lab.inbox.producer.sync.InboxSyncGate;
import com.acme.lab.inbox.support.EmlTextExtractor;
import com.acme.lab.inbox.support.InboundEmailHeaders;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Paridade {@code SyncAndEnqueueEmail.mjs}. */
@Service
public class SyncAndEnqueueService {

  private static final Logger log = LoggerFactory.getLogger(SyncAndEnqueueService.class);

  private final MailboxSource mailbox;
  private final InboxEmailRepository emails;
  private final EmailQueueProducer queueProducer;
  private final InboxPipelineEventService events;
  private final Optional<CloudflareKvConsumeAck> kvAck;
  private final InboxSyncGate syncGate;
  private final TransactionTemplate transactionTemplate;

  public SyncAndEnqueueService(
      MailboxSource mailbox,
      InboxEmailRepository emails,
      EmailQueueProducer queueProducer,
      InboxPipelineEventService events,
      InboxSyncGate syncGate,
      PlatformTransactionManager transactionManager,
      @Autowired(required = false) CloudflareKvConsumeAck kvAck) {
    this.mailbox = mailbox;
    this.emails = emails;
    this.queueProducer = queueProducer;
    this.events = events;
    this.syncGate = syncGate;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.kvAck = Optional.ofNullable(kvAck);
  }

  public record SyncStats(int inserted, int enqueued, int skipped) {}

  public SyncStats syncOnce() throws Exception {
    try {
      return syncGate.runExclusive(
          () ->
              transactionTemplate.execute(
                  status -> {
                    try {
                      return runSyncBatch();
                    } catch (Exception e) {
                      status.setRollbackOnly();
                      throw new SyncBatchException(e);
                    }
                  }));
    } catch (SyncBatchException e) {
      throw (Exception) e.getCause();
    }
  }

  private SyncStats runSyncBatch() throws Exception {
    List<PendingMailboxMessage> pending = mailbox.listPending();
    events.fetchPending(pending.size());
    int inserted = 0;
    int enqueued = 0;
    int skipped = 0;

    for (var msg : pending) {
      InboxEmailEntity email = emails.findBySourceKvId(msg.sourceKvId()).orElse(null);
      boolean newlyInserted = false;
      if (email == null) {
        email = new InboxEmailEntity();
        String rawMime = new String(msg.raw());
        email.setContent(EmlTextExtractor.extractBody(rawMime));
        email.setContentExtract(EmlTextExtractor.buildContentExtract(rawMime));
        email.setSubject(firstNonBlank(msg.subject(), InboundEmailHeaders.extractSubject(rawMime)));
        email.setEmailFrom(InboundEmailHeaders.extractFromAddress(rawMime));
        email.setSourceKvId(msg.sourceKvId());
        email.setStatus(EmailAttendanceStatus.PENDING);
        try {
          email = emails.saveAndFlush(email);
          String inboundMsgId = InboundEmailHeaders.extractMessageId(rawMime);
          if (inboundMsgId == null) {
            inboundMsgId = InboundEmailHeaders.labSyntheticMessageId(email.getId().toString());
          }
          email.setInboundMessageId(inboundMsgId);
          email = emails.saveAndFlush(email);
          inserted++;
          newlyInserted = true;
          events.syncItemInserted(email.getId(), msg.sourceKvId());
        } catch (DataIntegrityViolationException dup) {
          email =
              emails
                  .findBySourceKvId(msg.sourceKvId())
                  .orElseThrow(() -> dup);
          log.debug("sync_insert_race kvId={} emailId={}", msg.sourceKvId(), email.getId());
        }
      } else if (email.isQueued()) {
        skipped++;
        events.syncItemSkipped(email.getId(), msg.sourceKvId(), "already_queued");
        ackKv(msg.sourceKvId());
        continue;
      }

      queueProducer.publish(email.getId(), msg.sourceKvId());
      emails.markQueued(email.getId());
      events.dbMarkQueued(email.getId(), msg.sourceKvId());
      enqueued++;
      events.syncItemEnqueued(email.getId(), msg.sourceKvId(), msg.subject(), newlyInserted);
      ackKv(msg.sourceKvId());
      log.info("sync_item_done emailId={} kvId={} subject={}", email.getId(), msg.sourceKvId(), msg.subject());
    }

    for (InboxEmailEntity stale :
        emails.findNotQueuedByStatus(EmailAttendanceStatus.PENDING)) {
      queueProducer.publish(stale.getId(), stale.getSourceKvId());
      emails.markQueued(stale.getId());
      events.dbMarkQueued(stale.getId(), stale.getSourceKvId());
      enqueued++;
      events.reEnqueuePending(stale.getId(), stale.getSourceKvId());
      ackKv(stale.getSourceKvId());
      log.info("re_enqueue_pending emailId={}", stale.getId());
    }

    SyncStats stats = new SyncStats(inserted, enqueued, skipped);
    events.syncBatchDone(stats.inserted(), stats.enqueued(), stats.skipped());
    return stats;
  }

  private void ackKv(String kvId) {
    kvAck.ifPresent(ack -> ack.ackConsumed(kvId));
  }

  private static String firstNonBlank(String a, String b) {
    if (a != null && !a.isBlank()) {
      return a.trim();
    }
    if (b != null && !b.isBlank()) {
      return b.trim();
    }
    return null;
  }

  static final class SyncBatchException extends RuntimeException {
    SyncBatchException(Exception cause) {
      super(cause);
    }
  }
}