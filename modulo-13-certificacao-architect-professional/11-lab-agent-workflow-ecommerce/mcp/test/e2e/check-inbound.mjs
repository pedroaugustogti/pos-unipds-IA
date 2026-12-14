#!/usr/bin/env node
import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import pg from "pg";
import {
  extractMessageId,
  isLiveInbound,
  isSyntheticInbound,
} from "../../src/lib/email-inbound.mjs";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../..");
const infra = JSON.parse(await readFile(join(labRoot, "config/infra.json"), "utf8"));
const c = new pg.Client({
  connectionString: `postgresql://${infra.postgres.user}:${infra.postgres.password}@${infra.postgres.host}:${infra.postgres.port}/${infra.postgres.database}`,
});
await c.connect();
const r = await c.query(
  `SELECT id, status, queued, source_kv_id, content, created_at
   FROM emails ORDER BY created_at DESC LIMIT 8`,
);
for (const row of r.rows) {
  console.log(
    JSON.stringify(
      {
        id: row.id,
        status: row.status,
        queued: row.queued,
        kv: row.source_kv_id,
        live: isLiveInbound(row.content),
        synth: isSyntheticInbound(row.content),
        mid: extractMessageId(row.content),
        at: row.created_at,
      },
      null,
      2,
    ),
  );
}
await c.end();
