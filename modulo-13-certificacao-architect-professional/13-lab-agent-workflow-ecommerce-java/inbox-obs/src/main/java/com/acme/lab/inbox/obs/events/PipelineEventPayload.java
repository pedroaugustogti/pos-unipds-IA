package com.acme.lab.inbox.obs.events;

/** Payload tipado — serialização JSON só na borda ({@link PipelineEventPayloadSerde}). */
public sealed interface PipelineEventPayload
    permits PipelineEventPayload.Empty,
        PipelineEventPayload.KafkaConsume,
        PipelineEventPayload.PromptInjectionGate,
        PipelineEventPayload.TriageStart,
        PipelineEventPayload.TriageBriefReady,
        PipelineEventPayload.ConsumeError,
        PipelineEventPayload.DlqPublish,
        PipelineEventPayload.Retry,
        PipelineEventPayload.SyncItemInserted,
        PipelineEventPayload.SyncItemEnqueued,
        PipelineEventPayload.SyncItemSkipped,
        PipelineEventPayload.ReEnqueuePending,
        PipelineEventPayload.SyncBatchDone,
        PipelineEventPayload.KafkaPublish,
        PipelineEventPayload.DbMarkQueued,
        PipelineEventPayload.DbLoadHistory,
        PipelineEventPayload.ModelRouteStart,
        PipelineEventPayload.ModelRouteDone,
        PipelineEventPayload.FetchPending {

  enum Empty implements PipelineEventPayload {
    INSTANCE
  }

  record KafkaConsume(int attempt) implements PipelineEventPayload {}

  record PromptInjectionGate(boolean blocked, int matchCount, int scannedChars)
      implements PipelineEventPayload {}

  record TriageStart(boolean resolved, long durationMs, String mode) implements PipelineEventPayload {}

  record TriageBriefReady(String status, boolean resolved) implements PipelineEventPayload {}

  record ConsumeError(int retries, int kafkaAttempt, String error) implements PipelineEventPayload {}

  record DlqPublish(int retries) implements PipelineEventPayload {}

  record Retry(int retries, int nextAttempt) implements PipelineEventPayload {}

  record SyncItemInserted(String sourceKvId) implements PipelineEventPayload {}

  record SyncItemEnqueued(String sourceKvId, String subject, boolean newlyInserted)
      implements PipelineEventPayload {}

  record SyncItemSkipped(String sourceKvId, String reason) implements PipelineEventPayload {}

  record ReEnqueuePending(String sourceKvId) implements PipelineEventPayload {}

  record SyncBatchDone(int inserted, int enqueued, int skipped) implements PipelineEventPayload {}

  record KafkaPublish(String emailId) implements PipelineEventPayload {}

  record DbMarkQueued(String sourceKvId) implements PipelineEventPayload {}

  record DbLoadHistory(int replyCount) implements PipelineEventPayload {}

  record FetchPending(int pendingCount) implements PipelineEventPayload {}

  record ModelRouteStart(
      String focusKind,
      String model,
      int maxTurns,
      boolean inboundLive,
      int toolSurface)
      implements PipelineEventPayload {}

  record ModelRouteDone(
      String intent,
      java.util.List<String> toolsCalled,
      int turns,
      long inputTokens,
      long outputTokens,
      long cacheReadInputTokens,
      long cacheCreationInputTokens,
      boolean sendEmailOk,
      boolean resolved,
      String model,
      long durationMs)
      implements PipelineEventPayload {}
}