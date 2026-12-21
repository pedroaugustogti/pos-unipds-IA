package com.acme.lab.inbox.obs.events;

/** Fases do pipeline (`classpath:/pipeline/e2e-expected-phases.json`). */
public enum InboxPipelinePhase {
  KAFKA_CONSUME("kafka_consume"),
  DB_MARK_CONSUMED("db_mark_consumed"),
  PROMPT_INJECTION_GATE("prompt_injection_gate"),
  TRIAGE_BLOCKED("triage_blocked"),
  BUILD_TRIAGE_BRIEF("build_triage_brief"),
  MODEL_ROUTE("model_route"),
  LEAD_CASE_RUN("lead_case_run"),
  TRIAGE_START("triage_start"),
  TRIAGE_BRIEF_READY("triage_brief_ready"),
  CONSUME_ERROR("consume_error"),
  DLQ_PUBLISH("dlq_publish"),
  RETRY("retry"),
  SYNC_ITEM_INSERTED("sync_item_inserted"),
  SYNC_ITEM_ENQUEUED("sync_item_enqueued"),
  SYNC_ITEM_SKIPPED("sync_item_skipped"),
  RE_ENQUEUE_PENDING("re_enqueue_pending"),
  SYNC_BATCH_DONE("sync_batch_done"),
  DB_INSERT("db_insert"),
  KAFKA_PUBLISH("kafka_publish"),
  DB_MARK_QUEUED("db_mark_queued"),
  DB_LOAD_HISTORY("db_load_history"),
  MODEL_ROUTE_START("model_route_start"),
  MODEL_ROUTE_DONE("model_route_done"),
  FETCH_PENDING("fetch_pending");

  private final String wireName;

  InboxPipelinePhase(String wireName) {
    this.wireName = wireName;
  }

  public String wireName() {
    return wireName;
  }
}