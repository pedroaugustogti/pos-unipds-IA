/**
 * Consumer: Kafka → TriageBrief → model router → MCP tools
 * Usage: node apps/inbox-pipeline/src/cli/consume.mjs [--no-router]
 */
import {
  loadPipelineConfig,
  postgresConnectionString,
  labRoot,
} from "../config/load-config.mjs";
import { createStructuredLogger } from "../adapters/logging/structured-logger.mjs";
import { createEmailRepository } from "../adapters/postgres/email-repository.mjs";
import { createProcessEventsRepository } from "../adapters/postgres/process-events-repository.mjs";
import { createKafkaClients } from "../adapters/kafka/queue.mjs";
import {
  createAgentRouter,
  loadRouterConfig,
} from "../adapters/llm/agent-router.mjs";
import { createModelReliabilityStore } from "../adapters/fs/model-reliability-store.mjs";
import { createConsumeAndStartTriage } from "../use-cases/ConsumeAndStartTriage.mjs";
import { readFile } from "node:fs/promises";
import { join } from "node:path";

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

  const eventsRepo = createProcessEventsRepository(
    postgresConnectionString(obsConfig(infra)),
  );
  await eventsRepo.connect();

  const logger = createStructuredLogger({
    service: "inbox-consumer",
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
    const routerConfig = await loadRouterConfig(root || labRoot);
    const bare = routerConfig.bare !== false;
    const hasApiKey = Boolean(process.env.ANTHROPIC_API_KEY);
    const hasOauth = Boolean(process.env.CLAUDE_CODE_OAUTH_TOKEN);

    // --bare ignora login interativo / CLAUDE_CODE_OAUTH_TOKEN (docs Claude Code).
    // Produção PM2 depende de ANTHROPIC_API_KEY no .env (injetado pelo ecosystem).
    if (bare && !hasApiKey) {
      console.error(
        "[consumer] FATAL: router bare=true exige ANTHROPIC_API_KEY no .env (login Cursor/CLI não conta).",
      );
      console.error(
        "[consumer] Coloque sk-ant-… em .env e: pm2 delete lab-inbox-consume && pm2 start ecosystem.config.cjs",
      );
      process.exit(1);
    }
    if (!bare && !hasApiKey && !hasOauth) {
      console.error(
        "[consumer] FATAL: sem ANTHROPIC_API_KEY nem CLAUDE_CODE_OAUTH_TOKEN — sessões interativas não sobrevivem no PM2.",
      );
      process.exit(1);
    }

    agentRouter = createAgentRouter({
      root: root || labRoot,
      logger,
      routerConfig,
    });
    console.error(
      `[consumer] model router ON model=${process.env.ROUTER_MODEL || routerConfig.model || "haiku"} maxTurns=${routerConfig.maxTurns ?? 5} bare=${bare} auth=${hasApiKey ? "api_key" : "oauth_token"}`,
    );
  } else {
    console.error("[consumer] model router OFF (--no-router)");
  }

  let reliabilityConfig = null;
  try {
    reliabilityConfig = JSON.parse(
      await readFile(
        join(root || labRoot, "config", "model-reliability.json"),
        "utf8",
      ),
    );
  } catch {
    /* optional */
  }
  const reliabilityStore = createModelReliabilityStore(root || labRoot, {
    logPath: reliabilityConfig?.logPath,
  });

  const useCase = createConsumeAndStartTriage({
    emailRepo,
    queueConsumer,
    logger,
    agentRouter,
    maxRetries: infra.kafka.maxRetries ?? 3,
    reliabilityStore,
    reliabilityConfig,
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
