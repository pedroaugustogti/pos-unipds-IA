import { buildTriageBrief } from "../domain/triage-brief.mjs";
import { withPhase } from "../adapters/logging/structured-logger.mjs";

/**
 * Consume emailId → history → TriageBrief → model router (tools) → persist
 */
export function createConsumeAndStartTriage({
  emailRepo,
  queueConsumer,
  logger,
  agentRouter = null,
  maxRetries = 3,
}) {
  return {
    async execute() {
      await queueConsumer.run(async ({ emailId, attempt }) => {
        const corr = { correlationId: emailId, attempt };
        try {
          await withPhase(logger, "kafka_consume", async () => undefined, corr);

          await withPhase(
            logger,
            "db_mark_consumed",
            () => emailRepo.markConsumed(emailId),
            corr,
          );

          const history = await withPhase(
            logger,
            "db_load_history",
            () => emailRepo.loadHistory(emailId),
            corr,
          );

          if (!history) {
            throw new Error(`email not found: ${emailId}`);
          }

          const brief = await withPhase(
            logger,
            "build_triage_brief",
            async () => buildTriageBrief(history),
            corr,
          );

          let route = null;
          if (agentRouter) {
            route = await withPhase(
              logger,
              "model_route",
              () => agentRouter.route(brief),
              corr,
            );
          }

          const enriched = {
            ...brief,
            intent: route?.intent || brief.intent,
            route: route
              ? {
                  intent: route.intent,
                  toolsCalled: route.toolsCalled,
                  usage: route.usage,
                  turns: route.turns,
                  summary: route.summary?.slice(0, 2000),
                }
              : { skipped: true, reason: "no_router" },
          };

          await withPhase(
            logger,
            "triage_start",
            () => emailRepo.saveTriageBrief(emailId, enriched),
            {
              ...corr,
              focusKind: brief.focus.kind,
              focusId: brief.focus.id,
              intent: enriched.intent,
              replyCount: brief.replyCount,
              toolsCalled: route?.toolsCalled,
              usage: route?.usage,
            },
          );

          await logger.info({
            phase: "triage_brief_ready",
            ...corr,
            brief: {
              emailId: enriched.emailId,
              focus: enriched.focus,
              ids: enriched.ids,
              intent: enriched.intent,
              replyCount: enriched.replyCount,
              route: enriched.route,
            },
          });
        } catch (err) {
          const retries = await emailRepo.incrementRetry(emailId);
          await logger.error({
            phase: "consume_error",
            ...corr,
            retries,
            error: String(err?.message || err),
          });

          if (retries > maxRetries) {
            await withPhase(
              logger,
              "dlq_publish",
              () =>
                queueConsumer.publishDlq({
                  emailId,
                  error: String(err?.message || err),
                  retries,
                }),
              corr,
            );
            await emailRepo.updateStatus(emailId, "CANCELLED");
          } else {
            await withPhase(
              logger,
              "retry",
              () => queueConsumer.republish(emailId, retries + 1),
              { ...corr, retries },
            );
          }
        }
      });
    },

    async stop() {
      await queueConsumer.disconnect();
    },
  };
}
