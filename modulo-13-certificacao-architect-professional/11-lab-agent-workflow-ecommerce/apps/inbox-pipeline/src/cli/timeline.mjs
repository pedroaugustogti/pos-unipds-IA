/**
 * Timeline de observabilidade por email_id
 * Usage: node apps/inbox-pipeline/src/cli/timeline.mjs <emailId>
 */
import {
  loadPipelineConfig,
  postgresConnectionString,
} from "../config/load-config.mjs";
import { createProcessEventsRepository } from "../adapters/postgres/process-events-repository.mjs";

async function main() {
  const emailId = process.argv[2];
  if (!emailId) {
    console.error("usage: npm run inbox:timeline -- <emailId>");
    process.exit(1);
  }

  const { infra } = await loadPipelineConfig();
  const obs = infra.postgresObs || {
    ...infra.postgres,
    database: "ecommerce_obs",
  };
  const repo = createProcessEventsRepository(postgresConnectionString(obs));
  await repo.connect();

  try {
    const rows = await repo.listByEmailId(emailId);
    if (!rows.length) {
      console.error(`[timeline] no events for ${emailId}`);
      process.exit(2);
    }
    for (const r of rows) {
      const t = new Date(r.ts).toISOString();
      const dur =
        r.duration_ms != null ? ` ${r.duration_ms}ms` : "";
      console.log(
        `${t}  [${r.level}]  ${r.service}  ${r.phase}${dur}`,
      );
    }
    console.error(`[timeline] ${rows.length} events`);
  } finally {
    await repo.disconnect();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
