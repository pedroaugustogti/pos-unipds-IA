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

import {
  postgresConnectionString,
  resolvePgFromLab,
} from "../../../lib/resolve-pg.mjs";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../..");
const infraRaw = JSON.parse(
  await readFile(join(labRoot, "config/infra.json"), "utf8"),
);
const inboxPg = resolvePgFromLab(labRoot, infraRaw.postgres);
const c = new pg.Client({
  connectionString: postgresConnectionString(inboxPg),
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
