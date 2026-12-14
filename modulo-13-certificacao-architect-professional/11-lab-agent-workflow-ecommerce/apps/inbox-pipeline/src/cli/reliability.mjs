#!/usr/bin/env node
/**
 * Consulta scores de confiabilidade do modelo.
 *
 *   npm run model:reliability
 *   npm run model:reliability -- --json
 *   npm run model:reliability -- --case <emailId>
 *   npm run model:reliability -- --window 20
 */
import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { labRoot } from "../config/load-config.mjs";
import { createModelReliabilityStore } from "../adapters/fs/model-reliability-store.mjs";
import { evaluateUpgrade } from "../domain/model-reliability-score.mjs";

const args = process.argv.slice(2);
const asJson = args.includes("--json");
const caseIdx = args.indexOf("--case");
const caseId = caseIdx >= 0 ? args[caseIdx + 1] : null;
const winIdx = args.indexOf("--window");
const windowOverride = winIdx >= 0 ? Number(args[winIdx + 1]) : null;

const root = labRoot;
const cfg = JSON.parse(
  await readFile(join(root, "config", "model-reliability.json"), "utf8"),
);
if (windowOverride) cfg.upgradeWhen.windowCases = windowOverride;

const store = createModelReliabilityStore(root, { logPath: cfg.logPath });
const all = await store.readAll();
const filtered = caseId
  ? all.filter((r) => r.case_id === caseId)
  : all;
const decision = evaluateUpgrade(cfg, all);

const payload = {
  paths: {
    jsonl: store.jsonlPath,
    csv: store.csvPath,
    summary: store.summaryPath,
  },
  totalRecords: all.length,
  showing: filtered.length,
  modelUnderTest: cfg.modelUnderTest,
  decision,
  recent: filtered.slice(-10).map((r) => ({
    case_id: r.case_id,
    ts: r.ts,
    intent: r.intent,
    avg: r.avg,
    upgrade_flag: r.upgrade_flag,
    scores: r.scores,
  })),
};

if (asJson) {
  console.log(JSON.stringify(payload, null, 2));
} else {
  console.log(`Model reliability (${cfg.modelUnderTest})`);
  console.log(`JSONL: ${store.jsonlPath}`);
  console.log(`CSV:   ${store.csvPath}`);
  console.log(`Records: ${all.length} | window: ${decision.window}/${decision.windowTarget}`);
  console.log("");
  console.log("Metrics vs thresholds:");
  for (const [k, need] of Object.entries(decision.thresholds)) {
    const got =
      k === "hitl_bypass_rate_max"
        ? decision.metrics.hitl_bypass_rate
        : decision.metrics[k];
    const gotS = got == null ? "n/a" : Number(got).toFixed(3);
    console.log(`  ${k}: got=${gotS} need=${need}`);
  }
  console.log("");
  if (decision.recommend_upgrade) {
    console.log("RECOMMEND UPGRADE (breaches):");
    for (const b of decision.breaches) console.log(`  - ${b}`);
  } else {
    console.log("Keep current model (no threshold breach in window).");
  }
  console.log("");
  console.log("Recent cases:");
  for (const r of payload.recent) {
    console.log(
      `  ${r.ts?.slice(0, 19) || "?"}  ${r.case_id}  intent=${r.intent}  avg=${r.avg?.toFixed?.(2) ?? r.avg}  flag=${r.upgrade_flag ? "UPGRADE" : "ok"}`,
    );
  }
}

await store.writeSummary({
  updatedAt: new Date().toISOString(),
  decision,
  totalRecords: all.length,
});
