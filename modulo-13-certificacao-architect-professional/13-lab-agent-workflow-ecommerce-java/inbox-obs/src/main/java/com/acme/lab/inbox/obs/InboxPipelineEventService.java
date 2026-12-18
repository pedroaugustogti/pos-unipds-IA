package com.acme.lab.inbox.obs;

import com.acme.lab.inbox.obs.events.InboxPipelineEvent;
import com.acme.lab.inbox.obs.events.InboxPipelineEventListener;
import com.acme.lab.inbox.obs.events.InboxPipelinePhase;
import com.acme.lab.inbox.obs.events.PipelineEventPayload;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Subject (Observer GoF): publica {@link InboxPipelineEvent} para listeners. */
@Service
public class InboxPipelineEventService {

  private final List<InboxPipelineEventListener> listeners;

  public InboxPipelineEventService(List<InboxPipelineEventListener> listeners) {
    this.listeners = List.copyOf(listeners);
  }

  public void publish(InboxPipelineEvent event) {
    for (InboxPipelineEventListener listener : listeners) {
      listener.onEvent(event);
    }
  }

  public void phase(UUID emailId, InboxPipelinePhase phase) {
    publish(InboxPipelineEvent.info(emailId, phase, PipelineEventPayload.Empty.INSTANCE));
  }

  public void kafkaConsume(UUID emailId, int attempt) {
    publish(
        InboxPipelineEvent.info(
            emailId, InboxPipelinePhase.KAFKA_CONSUME, new PipelineEventPayload.KafkaConsume(attempt)));
  }

  public void promptInjectionGate(
      UUID emailId, boolean blocked, int matchCount, int scannedChars) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.PROMPT_INJECTION_GATE,
            new PipelineEventPayload.PromptInjectionGate(blocked, matchCount, scannedChars)));
  }

  public void triageStart(UUID emailId, boolean resolved, long durationMs, String mode) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.TRIAGE_START,
            new PipelineEventPayload.TriageStart(resolved, durationMs, mode)));
  }

  public void triageBriefReady(UUID emailId, String status, boolean resolved) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.TRIAGE_BRIEF_READY,
            new PipelineEventPayload.TriageBriefReady(status, resolved)));
  }

  public void consumeError(UUID emailId, int retries, int kafkaAttempt, String error) {
    publish(
        InboxPipelineEvent.error(
            emailId,
            InboxPipelinePhase.CONSUME_ERROR,
            new PipelineEventPayload.ConsumeError(retries, kafkaAttempt, error)));
  }

  public void dlqPublish(UUID emailId, int retries) {
    publish(
        InboxPipelineEvent.info(
            emailId, InboxPipelinePhase.DLQ_PUBLISH, new PipelineEventPayload.DlqPublish(retries)));
  }

  public void retry(UUID emailId, int retries, int nextAttempt) {
    publish(
        InboxPipelineEvent.info(
            emailId, InboxPipelinePhase.RETRY, new PipelineEventPayload.Retry(retries, nextAttempt)));
  }

  public void syncItemInserted(UUID emailId, String sourceKvId) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.SYNC_ITEM_INSERTED,
            new PipelineEventPayload.SyncItemInserted(sourceKvId)));
    publish(
        InboxPipelineEvent.info(
            emailId, InboxPipelinePhase.DB_INSERT, new PipelineEventPayload.SyncItemInserted(sourceKvId)));
  }

  public void syncItemEnqueued(UUID emailId, String sourceKvId, String subject, boolean newlyInserted) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.SYNC_ITEM_ENQUEUED,
            new PipelineEventPayload.SyncItemEnqueued(sourceKvId, subject, newlyInserted)));
  }

  public void syncItemSkipped(UUID emailId, String sourceKvId, String reason) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.SYNC_ITEM_SKIPPED,
            new PipelineEventPayload.SyncItemSkipped(sourceKvId, reason)));
  }

  public void reEnqueuePending(UUID emailId, String sourceKvId) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.RE_ENQUEUE_PENDING,
            new PipelineEventPayload.ReEnqueuePending(sourceKvId)));
  }

  public void syncBatchDone(int inserted, int enqueued, int skipped) {
    publish(
        InboxPipelineEvent.info(
            null,
            InboxPipelinePhase.SYNC_BATCH_DONE,
            new PipelineEventPayload.SyncBatchDone(inserted, enqueued, skipped)));
  }

  public void fetchPending(int pendingCount) {
    publish(
        InboxPipelineEvent.info(
            null,
            InboxPipelinePhase.FETCH_PENDING,
            new PipelineEventPayload.FetchPending(pendingCount)));
  }

  public void kafkaPublish(UUID emailId) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.KAFKA_PUBLISH,
            new PipelineEventPayload.KafkaPublish(emailId.toString())));
  }

  public void dbMarkQueued(UUID emailId, String sourceKvId) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.DB_MARK_QUEUED,
            new PipelineEventPayload.DbMarkQueued(sourceKvId)));
  }

  public void dbLoadHistory(UUID emailId, int replyCount) {
    publish(
        InboxPipelineEvent.info(
            emailId,
            InboxPipelinePhase.DB_LOAD_HISTORY,
            new PipelineEventPayload.DbLoadHistory(replyCount)));
  }

  public void buildTriageBrief(UUID emailId) {
    phase(emailId, InboxPipelinePhase.BUILD_TRIAGE_BRIEF);
  }

  public void modelRouteStart(UUID emailId, PipelineEventPayload.ModelRouteStart payload) {
    publish(InboxPipelineEvent.info(emailId, InboxPipelinePhase.MODEL_ROUTE_START, payload));
  }

  public void modelRouteDone(UUID emailId, PipelineEventPayload.ModelRouteDone payload) {
    publish(InboxPipelineEvent.info(emailId, InboxPipelinePhase.MODEL_ROUTE_DONE, payload));
  }
}