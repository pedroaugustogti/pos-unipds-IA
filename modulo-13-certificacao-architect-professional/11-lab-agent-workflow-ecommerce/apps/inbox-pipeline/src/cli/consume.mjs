/**
 * Consumer: Kafka → TriageBrief → model router → MCP tools
 * Usage: node apps/inbox-pipeline/src/cli/consume.mjs [--no-router]
 */
import {
  loadPipelineConfig,
  postgresConnectionString,
  resolveLabPath,
  labRoot,
} from "../config/load-config.mjs";
import { createStructuredLogger } from "../adapters/logging/structured-logger.mjs";
import { createEmailRepository } from "../adapters/postgres/email-repository.mjs";
import { createProcessEventsRepository } from "../adapters/postgres/process-events-repository.mjs";
import { createKafkaClients } from "../adapters/kafka/queue.mjs";
import { createAgentRouter } from "../adapters/llm/agent-router.mjs";
import { createConsumeAndStartTriage } from "../use-cases/ConsumeAndStartTriage.mjs";

function obsConfig(infra) {
  return (
    infra.postgresObs || {
      ...infra.postgres,
      database: "ecommerce_obs",
    }
  );
}

async function main() {
  const noRouter = process.argv.includes("--no-router");
  const { root, infra } = await loadPipelineConfig();
  const auditPath = resolveLabPath(root, "data/audit/inbox-pipeline.jsonl");

  const eventsRepo = createProcessEventsRepository(
    postgresConnectionString(obsConfig(infra)),
  );
  await eventsRepo.connect();

  const logger = createStructuredLogger({
    service: "inbox-consumer",
    auditPath,
    eventsRepo,
  });

  const emailRepo = createEmailRepository(
    postgresConnectionString(infra.postgres),
  );
  await emailRepo.connect();

  const kafka = createKafkaClients({
    brokers: infra.kafka.brokers,
    clientId: infra.kafka.consumerClientId || "lab-inbox-consumer",
    groupId: infra.kafka.groupId || "lab-inbox-triage",
    topics: infra.kafka.topics,
  });
  const queueConsumer = kafka.createConsumer();

  let agentRouter = null;
  if (!noRouter) {
    if (!process.env.ANTHROPIC_API_KEY) {
      console.error(
        "[consumer] ANTHROPIC_API_KEY missing — router disabled (use --no-router to silence)",
      );
    } else {
      agentRouter = createAgentRouter({
        root: root || labRoot,
        logger,
      });
      console.error("[consumer] model router ON (claude -p + MCP ecommerce)");
    }
  } else {
    console.error("[consumer] model router OFF (--no-router)");
  }

  const useCase = createConsumeAndStartTriage({
    emailRepo,
    queueConsumer,
    logger,
    agentRouter,
    maxRetries: infra.kafka.maxRetries ?? 3,
  });

  console.error(
    `[consumer] listening ${infra.kafka.topics.queue} group=${infra.kafka.groupId || "lab-inbox-triage"} (Ctrl+C to stop)`,
  );

  const shutdown = async () => {
    console.error("[consumer] shutting down…");
    await useCase.stop();
    await emailRepo.disconnect();
    await eventsRepo.disconnect();
    process.exit(0);
  };
  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);

  await useCase.execute();
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
