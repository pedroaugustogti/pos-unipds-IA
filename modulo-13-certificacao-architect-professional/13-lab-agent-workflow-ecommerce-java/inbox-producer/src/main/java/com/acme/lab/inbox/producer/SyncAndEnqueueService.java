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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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

  /** E-mail já gravado (commit feito) e pronto para ir à fila. */
  private record EnqueueItem(
      UUID emailId, String sourceKvId, String subject, boolean newlyInserted, boolean stale) {}

  /** Resultado da etapa de persistência: o que publicar e o que só precisa de ack no KV. */
  private record PersistedBatch(
      List<EnqueueItem> toEnqueue, List<String> kvIdsToAck, int inserted, int skipped) {}

  /**
   * Persistir → publicar → marcar. A gravação roda numa transação que termina antes de qualquer
   * publish no Kafka; assim o consumer nunca recebe um {@code emailId} que ainda não está visível
   * no banco. Se o publish falhar, o e-mail fica {@code PENDING} e não {@code queued}, e o próximo
   * sync o reenfileira.
   */
  public SyncStats syncOnce() throws Exception {
    return syncGate.runExclusive(
        () -> {
          PersistedBatch batch = persistPending();
          return enqueueAfterCommit(batch);
        });
  }

  private PersistedBatch persistPending() throws Exception {
    try {
      return transactionTemplate.execute(
          status -> {
            try {
              return persistPendingInTx();
            } catch (Exception e) {
              status.setRollbackOnly();
              throw new SyncBatchException(e);
            }
          });
    } catch (SyncBatchException e) {
      throw (Exception) e.getCause();
    }
  }

  private PersistedBatch persistPendingInTx() throws Exception {
    List<PendingMailboxMessage> pending = mailbox.listPending();
    events.fetchPending(pending.size());
    List<EnqueueItem> toEnqueue = new ArrayList<>();
    List<String> kvIdsToAck = new ArrayList<>();
    int inserted = 0;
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
        kvIdsToAck.add(msg.sourceKvId());
        continue;
      }
      toEnqueue.add(
          new EnqueueItem(email.getId(), msg.sourceKvId(), msg.subject(), newlyInserted, false));
    }

    Set<UUID> planned = new HashSet<>();
    toEnqueue.forEach(item -> planned.add(item.emailId()));
    for (InboxEmailEntity stale :
        emails.findNotQueuedByStatus(EmailAttendanceStatus.PENDING)) {
      if (planned.add(stale.getId())) {
        toEnqueue.add(
            new EnqueueItem(stale.getId(), stale.getSourceKvId(), null, false, true));
      }
    }
    return new PersistedBatch(toEnqueue, kvIdsToAck, inserted, skipped);
  }

  /** Roda fora da transação de gravação: cada e-mail já está commitado quando é publicado. */
  private SyncStats enqueueAfterCommit(PersistedBatch batch) {
    batch.kvIdsToAck().forEach(this::ackKv);
    int enqueued = 0;
    for (EnqueueItem item : batch.toEnqueue()) {
      queueProducer.publish(item.emailId(), item.sourceKvId());
      emails.markQueued(item.emailId());
      events.dbMarkQueued(item.emailId(), item.sourceKvId());
      enqueued++;
      if (item.stale()) {
        events.reEnqueuePending(item.emailId(), item.sourceKvId());
        log.info("re_enqueue_pending emailId={}", item.emailId());
      } else {
        events.syncItemEnqueued(
            item.emailId(), item.sourceKvId(), item.subject(), item.newlyInserted());
        log.info(
            "sync_item_done emailId={} kvId={} subject={}",
            item.emailId(),
            item.sourceKvId(),
            item.subject());
      }
      ackKv(item.sourceKvId());
    }

    SyncStats stats = new SyncStats(batch.inserted(), enqueued, batch.skipped());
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