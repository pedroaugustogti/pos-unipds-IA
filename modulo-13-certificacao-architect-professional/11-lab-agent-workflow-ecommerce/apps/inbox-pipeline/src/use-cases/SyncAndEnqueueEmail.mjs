import { withPhase } from "../adapters/logging/structured-logger.mjs";

/**
 * KV → INSERT emails → Kafka publish(id) → mark queued
 */
export function createSyncAndEnqueueEmail({
  inboxSource,
  emailRepo,
  queuePublisher,
  logger,
}) {
  return {
    async execute() {
      const pending = await withPhase(
        logger,
        "fetch_pending",
        () => inboxSource.listPending(),
      );

      let inserted = 0;
      let enqueued = 0;
      let skipped = 0;

      for (const msg of pending) {
        const existing = await emailRepo.findBySourceKvId(msg.kvId);
        let email = existing;

        if (!email) {
          const content = msg.raw.toString("utf8");
          const t0 = Date.now();
          try {
            email = await emailRepo.insertPending({
              content,
              sourceKvId: msg.kvId,
            });
            await logger.info({
              phase: "db_insert",
              durationMs: Date.now() - t0,
              correlationId: email.id,
              kvId: msg.kvId,
            });
          } catch (err) {
            await logger.error({
              phase: "db_insert",
              durationMs: Date.now() - t0,
              kvId: msg.kvId,
              error: String(err?.message || err),
            });
            throw err;
          }
          inserted += 1;
        } else if (email.queued) {
          skipped += 1;
          continue;
        }

        await withPhase(
          logger,
          "kafka_publish",
          () => queuePublisher.publish(email.id, { kvId: msg.kvId }),
          { correlationId: email.id, kvId: msg.kvId },
        );

        await withPhase(
          logger,
          "db_mark_queued",
          () => emailRepo.markQueued(email.id),
          { correlationId: email.id },
        );

        enqueued += 1;
        await logger.info({
          phase: "sync_item_done",
          correlationId: email.id,
          kvId: msg.kvId,
          subject: msg.subject,
        });
      }

      // Re-enqueue rows inserted but never queued (Kafka failed previously)
      const unqueued = await emailRepo.listUnqueued();
      for (const row of unqueued) {
        if (pending.some((p) => p.kvId === row.sourceKvId)) continue;
        await withPhase(
          logger,
          "kafka_publish",
          () => queuePublisher.publish(row.id),
          { correlationId: row.id },
        );
        await withPhase(
          logger,
          "db_mark_queued",
          () => emailRepo.markQueued(row.id),
          { correlationId: row.id },
        );
        enqueued += 1;
      }

      await logger.info({
        phase: "sync_done",
        inserted,
        enqueued,
        skipped,
        pendingCount: pending.length,
      });

      return { inserted, enqueued, skipped, pendingCount: pending.length };
    },
  };
}
