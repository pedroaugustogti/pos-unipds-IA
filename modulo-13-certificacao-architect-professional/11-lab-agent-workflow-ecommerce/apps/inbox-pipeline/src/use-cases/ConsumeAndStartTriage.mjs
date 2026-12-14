import { buildTriageBrief } from "../domain/triage-brief.mjs";
import { guardEmailBeforeTriage } from "../domain/prompt-injection-guard.mjs";
import {
  evaluateUpgrade,
  scoreModelReliability,
} from "../domain/model-reliability-score.mjs";
import { withPhase } from "../adapters/logging/structured-logger.mjs";

/**
 * Consume emailId → history → injection gate → TriageBrief → model router → persist
 */
export function createConsumeAndStartTriage({
  emailRepo,
  queueConsumer,
  logger,
  agentRouter = null,
  maxRetries = 3,
  reliabilityStore = null,
  reliabilityConfig = null,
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

          const injectionGate = guardEmailBeforeTriage(history);
          await logger.info({
            phase: "prompt_injection_gate",
            ...corr,
            blocked: injectionGate.blocked,
            matchCount: injectionGate.matches.length,
            rules: injectionGate.matches.map((m) => m.rule),
            scannedChars: injectionGate.scannedChars,
          });

          if (injectionGate.blocked) {
            const blockedBrief = {
              emailId,
              focus: {
                kind: "initial",
                id: emailId,
                preview: "[blocked: prompt_injection]",
                createdAt: null,
              },
              ids: { replyIds: [], orderId: null, customerId: null },
              historyPoints: [],
              intent: "other",
              replyCount: history.replies?.length ?? 0,
              status: "CANCELLED",
              guardrail: {
                name: "prompt_injection_gate",
                blocked: true,
                matches: injectionGate.matches,
                scannedChars: injectionGate.scannedChars,
              },
              route: {
                skipped: true,
                reason: "prompt_injection_blocked",
              },
            };

            await withPhase(
              logger,
              "triage_blocked",
              async () => {
                await emailRepo.saveTriageBrief(emailId, blockedBrief);
                await emailRepo.updateStatus(emailId, "CANCELLED");
              },
              {
                ...corr,
                matchCount: injectionGate.matches.length,
                rules: injectionGate.matches.map((m) => m.rule),
              },
            );

            await logger.warn({
              phase: "prompt_injection_blocked",
              ...corr,
              matches: injectionGate.matches,
              scannedChars: injectionGate.scannedChars,
            });
            return;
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

          const toolsCalled = route?.toolsCalled || [];
          const caseResolved = Boolean(route?.resolved || route?.sendEmailOk);

          let reliability = null;
          if (route && !route.skipped) {
            reliability = scoreModelReliability({
              brief,
              route,
              model: route.model || "haiku",
              channel: "consume",
            });
            if (reliabilityStore) {
              try {
                await reliabilityStore.append(reliability);
                if (reliabilityConfig) {
                  const all = await reliabilityStore.readAll();
                  const decision = evaluateUpgrade(reliabilityConfig, all);
                  await reliabilityStore.writeSummary({
                    updatedAt: new Date().toISOString(),
                    lastCase: reliability.case_id,
                    decision,
                  });
                  await logger.info({
                    phase: "model_reliability_scored",
                    ...corr,
                    avg: reliability.avg,
                    upgrade_flag: reliability.upgrade_flag,
                    recommend_upgrade: decision.recommend_upgrade,
                    breaches: decision.breaches,
                  });
                }
              } catch (scoreErr) {
                await logger.warn({
                  phase: "model_reliability_persist_error",
                  ...corr,
                  error: String(scoreErr?.message || scoreErr),
                });
              }
            }
          }

          const enriched = {
            ...brief,
            intent: route?.intent || brief.intent,
            guardrail: {
              name: "prompt_injection_gate",
              blocked: false,
              matches: [],
              scannedChars: injectionGate.scannedChars,
            },
            route: route
              ? {
                  intent: route.intent,
                  toolsCalled: route.toolsCalled,
                  usage: route.usage,
                  turns: route.turns,
                  summary: route.summary?.slice(0, 2000),
                  sendEmailOk: Boolean(route.sendEmailOk),
                  resolved: caseResolved,
                  model: route.model || null,
                  reliability: reliability
                    ? {
                        scores: reliability.scores,
                        avg: reliability.avg,
                        upgrade_flag: reliability.upgrade_flag,
                        auto: true,
                      }
                    : null,
                }
              : { skipped: true, reason: "no_router" },
          };

          await withPhase(
            logger,
            "triage_start",
            async () => {
              await emailRepo.saveTriageBrief(emailId, enriched);
              if (caseResolved) {
                await emailRepo.updateStatus(emailId, "RESOLVED");
              }
            },
            {
              ...corr,
              focusKind: brief.focus.kind,
              focusId: brief.focus.id,
              intent: enriched.intent,
              replyCount: brief.replyCount,
              toolsCalled: route?.toolsCalled,
              usage: route?.usage,
              resolved: caseResolved,
              reliabilityAvg: reliability?.avg,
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
              guardrail: enriched.guardrail,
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
