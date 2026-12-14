/**
 * Build markdown report from process_events + triage for runId
 * Usage: node .../build_report.mjs <runId>
 */
import { mkdir, writeFile, readFile } from "node:fs/promises";
import { join } from "node:path";
import pg from "pg";
import { loadE2eConfig } from "../lib/expectations.mjs";
import {
  postgresConnectionString,
  resolvePgFromLab,
} from "../../../../lib/resolve-pg.mjs";

const { Client } = pg;

async function main() {
  const runId = process.argv[2];
  if (!runId) {
    console.error("usage: build_report.mjs <runId>");
    process.exit(1);
  }

  const { cfg, labRoot } = await loadE2eConfig();
  const infraRaw = JSON.parse(
    await readFile(join(labRoot, "config", "infra.json"), "utf8"),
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

  const lines = [
    `# E2E Report — ${runId}`,
    "",
    `Generated: ${new Date().toISOString()}`,
    "",
  ];

  let totalIn = 0;
  let totalOut = 0;
  const gaps = [];
  const flowImprovements = [];
  const obsImprovements = [];

  try {
    for (const c of cfg.cases) {
      const emailRes = await inbox.query(
        `SELECT id, status, queued, created_at, content
         FROM emails
         WHERE content LIKE $1 AND content LIKE $2
         ORDER BY created_at DESC LIMIT 1`,
        [`%E2E_RUN=${runId}%`, `%${c.tag}%`],
      );
      const row = emailRes.rows[0];
      lines.push(`## ${c.tag}`);
      if (!row) {
        lines.push(`- **MISSING** in DB`);
        gaps.push(`${c.tag} never landed in emails table`);
        lines.push("");
        continue;
      }

      const triage = await inbox.query(
        `SELECT brief, created_at FROM email_triage_runs
         WHERE email_id=$1 ORDER BY id DESC LIMIT 1`,
        [row.id],
      );
      const brief = triage.rows[0]?.brief;
      const usage = brief?.route?.usage || {};
      totalIn += Number(usage.input_tokens || 0);
      totalOut += Number(usage.output_tokens || 0);

      lines.push(`- email_id: \`${row.id}\``);
      lines.push(`- status: ${row.status} · queued: ${row.queued}`);
      lines.push(
        `- intent: ${brief?.route?.intent || brief?.intent || "?"} (expected ${c.expectedIntent})`,
      );
      lines.push(
        `- tools: ${(brief?.route?.toolsCalled || []).join(", ") || "(none)"}`,
      );
      lines.push(
        `- tokens: in=${usage.input_tokens ?? 0} out=${usage.output_tokens ?? 0}`,
      );
      if (brief?.route?.summary) {
        lines.push(`- summary: ${String(brief.route.summary).slice(0, 400)}`);
      }

      const events = await obs.query(
        `SELECT ts, service, phase, level, duration_ms, payload
         FROM process_events WHERE email_id=$1
         ORDER BY ts ASC, id ASC`,
        [row.id],
      );
      lines.push("");
      lines.push("| ts | service | phase | ms |");
      lines.push("|----|---------|-------|----|");
      for (const e of events.rows) {
        lines.push(
          `| ${new Date(e.ts).toISOString()} | ${e.service} | ${e.phase} | ${e.duration_ms ?? ""} |`,
        );
      }

      const phases = events.rows.map((e) => e.phase);
      if (!phases.includes("model_route_done")) {
        gaps.push(`${c.tag}: model_route_done missing`);
      }
      if (
        (brief?.route?.intent || brief?.intent) !== c.expectedIntent
      ) {
        gaps.push(
          `${c.tag}: intent mismatch got=${brief?.route?.intent || brief?.intent}`,
        );
      }
      lines.push("");
    }
  } finally {
    await inbox.end();
    await obs.end();
  }

  // Heuristic improvements from known lab state
  flowImprovements.push(
    "Expor consume one-shot (drain N messages) para CI sem processo longo",
  );
  flowImprovements.push(
    "Propagar correlationId no db_insert sempre (já parcial)",
  );
  obsImprovements.push(
    "Indexar E2E_RUN / subject no emails para lookup sem LIKE em content",
  );
  obsImprovements.push(
    "Gravar usage agregado por run_id em tabela dedicada",
  );
  if (!totalIn && !totalOut) {
    gaps.push("Nenhum token registrado — router pode não ter rodado ou usage não veio no result SDK");
  }

  lines.push("## Tokens");
  lines.push("");
  lines.push(`- input_tokens total: **${totalIn}**`);
  lines.push(`- output_tokens total: **${totalOut}**`);
  lines.push("");
  lines.push("## Gaps");
  lines.push("");
  for (const g of gaps.length ? gaps : ["(nenhum crítico detectado)"]) {
    lines.push(`- ${g}`);
  }
  lines.push("");
  lines.push("## Melhorias de fluxo");
  lines.push("");
  for (const g of flowImprovements) lines.push(`- ${g}`);
  lines.push("");
  lines.push("## Melhorias de observabilidade");
  lines.push("");
  for (const g of obsImprovements) lines.push(`- ${g}`);
  lines.push("");

  const outDir = join(labRoot, "data", "e2e-reports");
  await mkdir(outDir, { recursive: true });
  const outPath = join(outDir, `e2e-${runId}.md`);
  await writeFile(outPath, lines.join("\n"), "utf8");
  console.log(outPath);
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
