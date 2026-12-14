/**
 * Assert E2E: emails + triage_runs + process_events for a runId marker
 * Usage: node .../assert_pipeline.mjs <runId>
 */
import { readFile } from "node:fs/promises";
import pg from "pg";
import {
  loadE2eConfig,
  matchTool,
} from "../lib/expectations.mjs";
import {
  postgresConnectionString,
  resolvePgFromLab,
} from "../../../../lib/resolve-pg.mjs";

const { Client } = pg;

async function main() {
  const runId = process.argv[2];
  const onlyTag = process.argv.includes("--case")
    ? process.argv[process.argv.indexOf("--case") + 1]
    : null;
  if (!runId) {
    console.error("usage: assert_pipeline.mjs <runId> [--case E2E-DELAY]");
    process.exit(1);
  }

  const { cfg, labRoot } = await loadE2eConfig();
  const cases = onlyTag
    ? cfg.cases.filter((c) => c.tag === onlyTag)
    : cfg.cases;
  if (!cases.length) {
    console.error(`no cases matched${onlyTag ? ` for --case ${onlyTag}` : ""}`);
    process.exit(1);
  }
  const infraRaw = JSON.parse(
    await readFile(`${labRoot}/config/infra.json`, "utf8"),
  );
  const inboxPg = resolvePgFromLab(labRoot, infraRaw.postgres);
  const obsPg = resolvePgFromLab(
    labRoot,
    infraRaw.postgresObs || {
      ...infraRaw.postgres,
      database: "ecommerce_obs",
    },
  );

  const inbox = new Client({
    connectionString: postgresConnectionString(inboxPg),
  });
  const obs = new Client({
    connectionString: postgresConnectionString(obsPg),
  });
  await inbox.connect();
  await obs.connect();

  const failures = [];
  const results = [];

  try {
    for (const c of cases) {
      const emailRes = await inbox.query(
        `SELECT id, status, queued, content
         FROM emails
         WHERE content LIKE $1
         ORDER BY created_at DESC
         LIMIT 1`,
        [`%E2E_RUN=${runId}%${c.tag.includes("REFUND") ? "" : ""}%`],
      );

      // tighter match: subject tag in content
      const emailRes2 = await inbox.query(
        `SELECT id, status, queued, content
         FROM emails
         WHERE content LIKE $1 AND content LIKE $2
         ORDER BY created_at DESC
         LIMIT 1`,
        [`%E2E_RUN=${runId}%`, `%${c.tag}%`],
      );

      const row = emailRes2.rows[0];
      if (!row) {
        failures.push(`${c.tag}: email not found in DB`);
        continue;
      }

      if (row.status !== "IN_PROCESS") {
        failures.push(`${c.tag}: status=${row.status} expected IN_PROCESS`);
      }
      if (!row.queued) failures.push(`${c.tag}: not queued`);

      const triage = await inbox.query(
        `SELECT brief FROM email_triage_runs
         WHERE email_id = $1
         ORDER BY id DESC LIMIT 1`,
        [row.id],
      );
      const brief = triage.rows[0]?.brief;
      if (!brief) {
        failures.push(`${c.tag}: no triage_run`);
      } else {
        const intent = brief.route?.intent || brief.intent;
        if (intent !== c.expectedIntent) {
          failures.push(
            `${c.tag}: intent=${intent} expected ${c.expectedIntent}`,
          );
        }
        const tools = brief.route?.toolsCalled || [];
        if (!matchTool(tools, c.expectedToolsAny)) {
          failures.push(
            `${c.tag}: tools=${JSON.stringify(tools)} expected any of ${c.expectedToolsAny}`,
          );
        }
      }

      const events = await obs.query(
        `SELECT phase FROM process_events
         WHERE email_id = $1
         ORDER BY ts ASC, id ASC`,
        [row.id],
      );
      const phases = events.rows.map((r) => r.phase);
      for (const p of cfg.expectedPhases) {
        if (!phases.includes(p) && !phases.some((x) => x.startsWith(p))) {
          // model_route wraps start/done; allow either
          if (p === "model_route_start" || p === "model_route_done") {
            if (!phases.includes(p)) {
              failures.push(`${c.tag}: missing phase ${p}`);
            }
          } else if (!phases.includes(p)) {
            failures.push(`${c.tag}: missing phase ${p}`);
          }
        }
      }

      results.push({
        tag: c.tag,
        emailId: row.id,
        intent: brief?.route?.intent || brief?.intent,
        tools: brief?.route?.toolsCalled,
        usage: brief?.route?.usage,
        phases,
      });
    }
  } finally {
    await inbox.end();
    await obs.end();
  }

  console.log(JSON.stringify({ runId, ok: failures.length === 0, results, failures }, null, 2));
  if (failures.length) process.exit(2);
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
