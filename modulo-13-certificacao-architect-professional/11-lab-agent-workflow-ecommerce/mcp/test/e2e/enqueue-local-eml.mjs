#!/usr/bin/env node
/**
 * Insert local .eml into emails + publish Kafka (bypass KV race).
 * Uso: node mcp/test/e2e/enqueue-local-eml.mjs <emlPath> [sourceKvId]
 */
import { readFile } from "node:fs/promises";
import { resolve } from "node:path";
import pg from "pg";
import { Kafka } from "kafkajs";
import { extractReadableEmailText } from "../../../apps/inbox-pipeline/src/domain/classify.mjs";

const emlPath = process.argv[2];
const sourceKvId = process.argv[3] || `local-${Date.now()}`;
if (!emlPath) {
  console.error("usage: enqueue-local-eml.mjs <emlPath> [sourceKvId]");
  process.exit(1);
}

const labRoot = resolve(import.meta.dirname, "../../..");
const infra = JSON.parse(await readFile(resolve(labRoot, "config/infra.json"), "utf8"));
const eml = await readFile(resolve(emlPath), "utf8");
const cs = `postgresql://${infra.postgres.user}:${infra.postgres.password}@${infra.postgres.host}:${infra.postgres.port}/${infra.postgres.database}`;
const c = new pg.Client({ connectionString: cs });
await c.connect();

const existing = await c.query(
  `SELECT id, status, queued FROM emails
   WHERE source_kv_id = $1 OR content = $2
   LIMIT 1`,
  [sourceKvId, eml],
);
if (existing.rowCount) {
  const row = existing.rows[0];
  if (!row.queued) {
    const kafka = new Kafka({ clientId: "e2e-requeue", brokers: infra.kafka.brokers });
    const p = kafka.producer();
    await p.connect();
    await p.send({
      topic: infra.kafka.topics.queue,
      messages: [{ key: row.id, value: JSON.stringify({ emailId: row.id, attempt: 1 }) }],
    });
    await c.query(
      `UPDATE emails SET queued = TRUE, queued_at = now() WHERE id = $1`,
      [row.id],
    );
    await p.disconnect();
  }
  console.log(JSON.stringify({ ok: true, reused: true, emailId: row.id, status: row.status }));
  await c.end();
  process.exit(0);
}

const extract = extractReadableEmailText(eml);
const ins = await c.query(
  `INSERT INTO emails (content, content_extract, status, source_kv_id)
   VALUES ($1, $2, 'PENDING', $3)
   RETURNING id, status, queued`,
  [eml, extract, sourceKvId],
);
const emailId = ins.rows[0].id;

const kafka = new Kafka({ clientId: "e2e-inject", brokers: infra.kafka.brokers });
const p = kafka.producer();
await p.connect();
await p.send({
  topic: infra.kafka.topics.queue,
  messages: [{ key: emailId, value: JSON.stringify({ emailId, attempt: 1 }) }],
});
await c.query(
  `UPDATE emails SET queued = TRUE, queued_at = now() WHERE id = $1`,
  [emailId],
);
await p.disconnect();
await c.end();

console.log(JSON.stringify({ ok: true, emailId, sourceKvId, queued: true }));
