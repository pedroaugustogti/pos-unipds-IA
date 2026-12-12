/**
 * Producer entry: sync inbox → DB → Kafka
 * Usage: node apps/inbox-pipeline/src/cli/sync.mjs [--fs]
 */
import {
  loadPipelineConfig,
  postgresConnectionString,
  resolveLabPath,
} from "../config/load-config.mjs";
import { createStructuredLogger } from "../adapters/logging/structured-logger.mjs";
import { createEmailRepository } from "../adapters/postgres/email-repository.mjs";
import { createProcessEventsRepository } from "../adapters/postgres/process-events-repository.mjs";
import { createKvInboxSource } from "../adapters/cloudflare/kv-inbox-source.mjs";
import { createFsInboxSource } from "../adapters/fs/fs-inbox-source.mjs";
import { createKafkaClients } from "../adapters/kafka/queue.mjs";
import { createSyncAndEnqueueEmail } from "../use-cases/SyncAndEnqueueEmail.mjs";

function obsConfig(infra) {
  return (
    infra.postgresObs || {
      ...infra.postgres,
      database: "ecommerce_obs",
    }
  );
}

async function main() {
  const useFs = process.argv.includes("--fs");
  const { root, inboxPoll, infra } = await loadPipelineConfig();
  const auditPath = resolveLabPath(root, "data/audit/inbox-pipeline.jsonl");

  const eventsRepo = createProcessEventsRepository(
    postgresConnectionString(obsConfig(infra)),
  );
  await eventsRepo.connect();

  const logger = createStructuredLogger({
    service: "inbox-producer",
    auditPath,
    eventsRepo,
  });

  const emailRepo = createEmailRepository(
    postgresConnectionString(infra.postgres),
  );
  await emailRepo.connect();

  const kafka = createKafkaClients({
    brokers: infra.kafka.brokers,
    clientId: infra.kafka.producerClientId || "lab-inbox-producer",
    topics: infra.kafka.topics,
  });
  const queuePublisher = kafka.createPublisher();
  await queuePublisher.connect();

  const inboxSource = useFs
    ? createFsInboxSource(resolveLabPath(root, infra.paths.inboxDir))
    : createKvInboxSource(inboxPoll);

  const useCase = createSyncAndEnqueueEmail({
    inboxSource,
    emailRepo,
    queuePublisher,
    logger,
  });

  try {
    const result = await useCase.execute();
    console.error(
      `[producer] inserted=${result.inserted} enqueued=${result.enqueued} skipped=${result.skipped}`,
    );
  } finally {
    await queuePublisher.disconnect();
    await emailRepo.disconnect();
    await eventsRepo.disconnect();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
