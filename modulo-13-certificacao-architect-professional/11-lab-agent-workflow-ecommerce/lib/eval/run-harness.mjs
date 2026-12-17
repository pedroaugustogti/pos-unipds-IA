#!/usr/bin/env node
/**
 * Harness de taxa de acerto (fase 3). Uso:
 *   node lib/eval/run-harness.mjs [--runs N] [--only 10001]
 *
 * 1. Lê os e-mails de referência de ecommerce_inbox.emails (PG_RO_URL, somente leitura).
 * 2. Grava cada um em data/harness/inbox/*.eml.
 * 3. Roda sdk/src/run-case.ts com HARNESS_DRY_RUN=1: refund nunca é executado; o gate só registra a decisão.
 * 4. Pontua cada execução com lib/eval/score.mjs e grava data/harness/acerto-<ts>.json.
 *
 * Não lê .env. As URLs vêm do ambiente do usuário.
 */
import { readFileSync, writeFileSync, mkdirSync, existsSync } from "node:fs";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { spawnSync } from "node:child_process";
import pg from "pg";
import { scoreRun, summarize } from "./score.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const args = process.argv.slice(2);
const argOf = (flag) => {
  const i = args.indexOf(flag);
  return i >= 0 ? args[i + 1] : undefined;
};
const cfg = JSON.parse(readFileSync(resolve(root, "config/test/acerto-cases.json"), "utf8"));
const runs = Number(argOf("--runs") ?? cfg.runs_per_case ?? 5);
const only = argOf("--only");

const url = process.env.PG_RO_URL;
if (!url) throw new Error("defina PG_RO_URL (role somente leitura)");

const cases = cfg.cases.filter((c) => !only || c.order_id === only);
const pool = new pg.Pool({ connectionString: url, max: 1 });
const inboxDir = resolve(root, "data/harness/inbox");
mkdirSync(inboxDir, { recursive: true });

const tsxCli = resolve(root, "node_modules/tsx/dist/cli.mjs");
if (!existsSync(tsxCli)) throw new Error("tsx não instalado: rode npm install");

const results = [];
const usageTotal = { input_tokens: 0, output_tokens: 0, cache_read_input_tokens: 0, cache_creation_input_tokens: 0 };
const started = new Date().toISOString();

try {
  for (const c of cases) {
    const { rows } = await pool.query("SELECT content FROM emails WHERE id = $1", [c.email_id]);
    if (!rows.length) throw new Error(`e-mail ${c.email_id} ausente em ecommerce_inbox.emails`);
    for (let i = 1; i <= runs; i++) {
      const name = `${c.order_id}-r${i}.eml`;
      const emlPath = resolve(inboxDir, name);
      writeFileSync(emlPath, rows[0].content, "utf8");
      // Sem shell: caminhos com espaço (ex.: "Pedro Augusto") quebrariam os argumentos.
      const run = spawnSync(process.execPath, [tsxCli, "sdk/src/run-case.ts", emlPath], {
        cwd: root,
        env: { ...process.env, HARNESS_DRY_RUN: "1" },
        encoding: "utf8",
        maxBuffer: 64 * 1024 * 1024,
      });
      const reportPath = resolve(root, "data/cases", `${name}.json`);
      const report = existsSync(reportPath) ? JSON.parse(readFileSync(reportPath, "utf8")) : null;
      const score = report ? scoreRun(c, report) : { pass: false, checks: { report_written: false } };
      for (const t of report?.metrics?.turn_usage ?? []) {
        for (const k of Object.keys(usageTotal)) usageTotal[k] += t[k] ?? 0;
      }
      results.push({
        caseId: c.order_id,
        run: i,
        pass: score.pass,
        checks: score.checks,
        exit_code: run.status,
        trace_id: report?.trace_id ?? null,
        turns: report?.metrics?.turns ?? null,
        outcome: report?.result?.outcome ?? null,
        refund_attempts: report?.refund_attempts ?? null,
        refunds_would_execute: report?.refunds_would_execute?.length ?? null,
        duration_ms: report?.metrics?.duration_ms ?? null,
        turn_usage: report?.metrics?.turn_usage ?? [],
        problems: report?.problems ?? [],
      });
      console.log(`[harness] ${c.order_id} r${i}: ${score.pass ? "PASS" : "FAIL"} outcome=${report?.result?.outcome ?? "-"}`);
    }
  }
} finally {
  await pool.end();
}

const summary = summarize(results.map((r) => ({ caseId: r.caseId, pass: r.pass })));
const out = {
  started,
  finished: new Date().toISOString(),
  dry_run: true,
  runs_per_case: runs,
  summary,
  usage_total: usageTotal,
  results,
};
mkdirSync(resolve(root, "data/harness"), { recursive: true });
const outPath = resolve(root, "data/harness", `acerto-${started.replace(/[:.]/g, "-")}.json`);
writeFileSync(outPath, JSON.stringify(out, null, 2) + "\n", "utf8");
console.log(JSON.stringify({ taxa: summary.rate, passed: summary.passed, total: summary.total, by_case: summary.by_case, out: outPath }, null, 2));
