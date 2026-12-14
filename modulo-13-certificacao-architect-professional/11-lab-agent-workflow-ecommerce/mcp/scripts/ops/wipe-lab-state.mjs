#!/usr/bin/env node
/**
 * Zera estado do lab: inbox (+ idempotência), obs, pedidos EverShop, Kafka topics.
 * Mantém customer EverShop.
 * Uso: node mcp/scripts/ops/wipe-lab-state.mjs
 */
import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import pg from "pg";
import { Kafka } from "kafkajs";
import {
  postgresConnectionString,
  resolvePgFromLab,
} from "../../../lib/resolve-pg.mjs";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../..");
const infraRaw = JSON.parse(
  await readFile(join(labRoot, "config/infra.json"), "utf8"),
);
const infra = {
  ...infraRaw,
  postgres: resolvePgFromLab(labRoot, infraRaw.postgres),
  postgresObs: resolvePgFromLab(
    labRoot,
    infraRaw.postgresObs || {
      ...infraRaw.postgres,
      database: "ecommerce_obs",
    },
  ),
  postgresEvershop: resolvePgFromLab(labRoot, infraRaw.postgresEvershop),
};

function cs(cfg) {
  return postgresConnectionString(cfg);
}

async function wipeInbox() {
  const c = new pg.Client({ connectionString: cs(infra.postgres) });
  await c.connect();
  await c.query(
    "TRUNCATE email_triage_runs, email_replies, emails RESTART IDENTITY CASCADE",
  );
  try {
    await c.query("TRUNCATE email_send_idempotency RESTART IDENTITY CASCADE");
  } catch {
    /* migration 008 ainda não aplicada */
  }
  try {
    await c.query("TRUNCATE inbox_messages RESTART IDENTITY CASCADE");
  } catch {
    /* optional legacy */
  }
  const counts = await c.query(
    `SELECT
      (SELECT count(*)::int FROM emails) AS emails,
      (SELECT count(*)::int FROM email_replies) AS replies,
      (SELECT count(*)::int FROM email_triage_runs) AS triage`,
  );
  console.log("inbox", counts.rows[0]);
  await c.end();
}

async function wipeObs() {
  const cfg = infra.postgresObs || { ...infra.postgres, database: "ecommerce_obs" };
  const c = new pg.Client({ connectionString: cs(cfg) });
  await c.connect();
  const tables = await c.query(
    `SELECT tablename FROM pg_tables WHERE schemaname = 'public' ORDER BY 1`,
  );
  for (const { tablename } of tables.rows) {
    try {
      await c.query(`TRUNCATE TABLE "${tablename}" RESTART IDENTITY CASCADE`);
      console.log("obs truncated", tablename);
    } catch (e) {
      console.log("obs skip", tablename, e.message);
    }
  }
  await c.end();
}

async function wipeEvershop() {
  const c = new pg.Client({ connectionString: cs(infra.postgresEvershop) });
  await c.connect();
  const stmts = [
    'TRUNCATE order_activity RESTART IDENTITY CASCADE',
    'TRUNCATE payment_transaction RESTART IDENTITY CASCADE',
    'TRUNCATE shipment RESTART IDENTITY CASCADE',
    'TRUNCATE "order_item" RESTART IDENTITY CASCADE',
    'TRUNCATE "order" RESTART IDENTITY CASCADE',
    'TRUNCATE cart_item RESTART IDENTITY CASCADE',
    'TRUNCATE cart RESTART IDENTITY CASCADE',
  ];
  for (const s of stmts) {
    try {
      await c.query(s);
      console.log("evershop", s.split(/\s+/)[1]);
    } catch (e) {
      console.log("evershop fail", s, e.message);
    }
  }
  const orders = await c.query('SELECT count(*)::int AS n FROM "order"');
  const customers = await c.query("SELECT count(*)::int AS n FROM customer");
  console.log("evershop counts", {
    orders: orders.rows[0].n,
    customers: customers.rows[0].n,
  });
  await c.end();
}

async function wipeKafka() {
  const kafka = new Kafka({ clientId: "lab-wipe", brokers: infra.kafka.brokers });
  const admin = kafka.admin();
  await admin.connect();
  const topics = Object.values(infra.kafka.topics);
  try {
    await admin.deleteTopics({ topics, timeout: 15_000 });
    console.log("kafka deleted", topics);
  } catch (e) {
    console.log("kafka delete", e.message);
  }
  await new Promise((r) => setTimeout(r, 2500));
  await admin.createTopics({
    topics: topics.map((topic) => ({
      topic,
      numPartitions: 3,
      replicationFactor: 1,
    })),
    waitForLeaders: true,
  });
  console.log("kafka created", topics);
  await admin.disconnect();
}

await wipeInbox();
await wipeObs();
await wipeEvershop();
await wipeKafka();
console.log("WIPE_DONE");
