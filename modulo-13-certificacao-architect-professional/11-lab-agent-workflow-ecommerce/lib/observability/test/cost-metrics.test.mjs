import assert from "node:assert/strict";
import { mkdtempSync, rmSync, writeFileSync, readFileSync, existsSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { loadPricing, turnCost } from "../cost.mjs";
import { aggregate, histogram, buildMetricsFile } from "../metrics.mjs";

const root = resolve(import.meta.dirname, "../../..");
const pricing = loadPricing(root);

// custo: Haiku 5.5 faixa padrão (100k input = 0,01 USD; até 100k tokens de prompt)
{
  const c = turnCost(pricing, "claude-haiku-5-5", { input_tokens: 100_000 });
  assert.equal(c.cost_usd, 0.01);
  assert.equal(c.tier, "standard");
}

// id com sufixo de data resolve pelo prefixo
{
  const c = turnCost(pricing, "claude-haiku-5-5-20261001", { output_tokens: 1_000_000 });
  assert.equal(c.cost_usd, 0.5);
  assert.equal(c.priced_model, "claude-haiku-5-5");
}

// prompt acima de 100k: tier de preço maior (cache conta no prompt)
{
  const c = turnCost(pricing, "claude-haiku-5-5", { input_tokens: 50_000, cache_read_input_tokens: 60_000 });
  assert.equal(c.tier, "over_threshold");
  assert.equal(c.cost_usd, Number((50_000 * 0.5 / 1e6 + 60_000 * 0.05 / 1e6).toFixed(8)));
}

// modelo desconhecido: custo null, nunca zero silencioso
assert.equal(turnCost(pricing, "modelo-inexistente", { input_tokens: 10 }).cost_usd, null);

// histograma: bucket e overflow
{
  const h = histogram([100, 600, 90000]);
  assert.equal(h.buckets[0].count, 1);
  assert.equal(h.buckets[2].count, 1);
  assert.equal(h.overflow, 1);
  assert.equal(h.count, 3);
}

// agregação por caso a partir de llm.turn e case_end
{
  const lines = [
    { phase: "llm.turn", case_id: "a.eml", trace_id: "t1", input_tokens: 100, output_tokens: 10, cache_read_input_tokens: 5, cache_creation_input_tokens: 0, latency_ms: 800, cost_usd: 0.001 },
    { phase: "llm.turn", case_id: "a.eml", trace_id: "t1", input_tokens: 200, output_tokens: 20, cache_read_input_tokens: 0, cache_creation_input_tokens: 0, latency_ms: 1500, cost_usd: 0.002 },
    { phase: "llm.turn", case_id: "a.eml", trace_id: "t1", input_tokens: 1, output_tokens: 1, latency_ms: 1, cost_usd: null },
    { phase: "case_end", case_id: "a.eml", trace_id: "t1", outcome: "auto_refund", status: "ok", duration_ms: 9000 },
    { phase: "case_end", case_id: "b.eml", trace_id: "t2", outcome: "hitl_pending", status: "ok", duration_ms: 4000 },
  ].map((o) => JSON.stringify(o));
  const r = aggregate(lines);
  const a = r.cases.find((c) => c.case === "a.eml");
  assert.equal(a.turns, 3);
  assert.equal(a.tokens.input, 301);
  assert.equal(a.tokens.cache_read, 5);
  assert.equal(a.cost_usd, 0.003);
  assert.equal(a.cost_unknown_turns, 1);
  assert.equal(a.outcome, "auto_refund");
  assert.equal(r.counters.cases_total, 2);
  assert.equal(r.counters.cases_by_outcome.hitl_pending, 1);
  assert.equal(r.histograms.turn_latency_ms.count, 3);
  assert.equal(r.histograms.case_duration_ms.count, 2);
}

// arquivo de métricas gravado e sem linhas inválidas quebrando
{
  const dir = mkdtempSync(join(tmpdir(), "metrics-"));
  try {
    const audit = join(dir, "run.jsonl");
    writeFileSync(audit, "linha quebrada\n" + JSON.stringify({ phase: "case_end", case_id: "x", outcome: "no_refund", status: "ok", duration_ms: 1 }) + "\n");
    const out = join(dir, "out/metrics.json");
    buildMetricsFile(audit, out);
    assert.ok(existsSync(out));
    assert.equal(JSON.parse(readFileSync(out, "utf8")).counters.cases_total, 1);
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

console.log("cost and metrics tests: ok");
