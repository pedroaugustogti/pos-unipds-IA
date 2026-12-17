/**
 * Métricas agregadas por caso a partir das linhas llm.turn, llm.case e case_end do JSONL de auditoria.
 * Contadores: casos por outcome/status, tokens por direção, custo estimado, turns.
 * Histogramas: latência por turn e duração por caso (buckets fixos em ms).
 * Saída: JSON (data/audit/metrics.json). Sem exportação externa (fase 5).
 *
 *   npm run obs:metrics            → lê data/audit/sdk-runner.jsonl
 */
import { readFileSync, writeFileSync, existsSync, mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

export const LATENCY_BUCKETS_MS = [250, 500, 1000, 2000, 5000, 10000, 30000, 60000];

/** @param {number[]} values @param {number[]} bounds */
export function histogram(values, bounds = LATENCY_BUCKETS_MS) {
  const counts = bounds.map(() => 0);
  let overflow = 0;
  let sum = 0;
  for (const v of values) {
    sum += v;
    const i = bounds.findIndex((b) => v <= b);
    if (i === -1) overflow++;
    else counts[i]++;
  }
  return {
    buckets: bounds.map((le, i) => ({ le, count: counts[i] })),
    overflow,
    count: values.length,
    sum,
  };
}

/** @param {string[]} lines JSONL brutas */
export function aggregate(lines) {
  const cases = new Map();
  const getCase = (id) => {
    if (!cases.has(id)) {
      cases.set(id, {
        case: id,
        trace_id: null,
        turns: 0,
        tokens: { input: 0, output: 0, cache_read: 0, cache_write: 0 },
        cost_usd: 0,
        cost_unknown_turns: 0,
        turn_latency_ms: [],
        duration_ms: null,
        outcome: null,
        status: null,
      });
    }
    return cases.get(id);
  };

  for (const raw of lines) {
    if (!raw.trim()) continue;
    let e;
    try {
      e = JSON.parse(raw);
    } catch {
      continue;
    }
    const id = e.case_id ?? "unknown";
    if (e.phase === "llm.turn") {
      const c = getCase(id);
      c.trace_id ??= e.trace_id ?? null;
      c.turns++;
      c.tokens.input += e.input_tokens ?? 0;
      c.tokens.output += e.output_tokens ?? 0;
      c.tokens.cache_read += e.cache_read_input_tokens ?? 0;
      c.tokens.cache_write += e.cache_creation_input_tokens ?? 0;
      if (typeof e.cost_usd === "number") c.cost_usd += e.cost_usd;
      else c.cost_unknown_turns++;
      if (typeof e.latency_ms === "number") c.turn_latency_ms.push(e.latency_ms);
    } else if (e.phase === "case_end") {
      const c = getCase(id);
      c.trace_id ??= e.trace_id ?? null;
      c.outcome = e.outcome ?? null;
      c.status = e.status ?? null;
      c.duration_ms = typeof e.duration_ms === "number" ? e.duration_ms : c.duration_ms;
    }
  }

  const list = [...cases.values()].map((c) => ({ ...c, cost_usd: Number(c.cost_usd.toFixed(8)) }));
  const counters = {
    cases_total: list.length,
    cases_by_outcome: {},
    cases_by_status: {},
    turns_total: 0,
    tokens_total: { input: 0, output: 0, cache_read: 0, cache_write: 0 },
    cost_usd_total: 0,
    cost_unknown_turns: 0,
  };
  for (const c of list) {
    counters.cases_by_outcome[c.outcome ?? "none"] = (counters.cases_by_outcome[c.outcome ?? "none"] ?? 0) + 1;
    counters.cases_by_status[c.status ?? "none"] = (counters.cases_by_status[c.status ?? "none"] ?? 0) + 1;
    counters.turns_total += c.turns;
    for (const k of Object.keys(counters.tokens_total)) counters.tokens_total[k] += c.tokens[k];
    counters.cost_usd_total += c.cost_usd;
    counters.cost_unknown_turns += c.cost_unknown_turns;
  }
  counters.cost_usd_total = Number(counters.cost_usd_total.toFixed(8));

  const turnLatencies = list.flatMap((c) => c.turn_latency_ms);
  const durations = list.map((c) => c.duration_ms).filter((d) => typeof d === "number");
  return {
    counters,
    histograms: {
      turn_latency_ms: histogram(turnLatencies),
      case_duration_ms: histogram(durations),
    },
    cases: list.map(({ turn_latency_ms, ...rest }) => rest),
  };
}

/** @param {string} auditPath @param {string} outPath */
export function buildMetricsFile(auditPath, outPath) {
  const lines = existsSync(auditPath) ? readFileSync(auditPath, "utf8").split("\n") : [];
  const result = { generated_at: new Date().toISOString(), source: auditPath, ...aggregate(lines) };
  mkdirSync(dirname(outPath), { recursive: true });
  writeFileSync(outPath, JSON.stringify(result, null, 2) + "\n", "utf8");
  return result;
}

// CLI
if (process.argv[1] && fileURLToPath(import.meta.url) === resolve(process.argv[1])) {
  const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
  const r = buildMetricsFile(resolve(root, "data/audit/sdk-runner.jsonl"), resolve(root, "data/audit/metrics.json"));
  console.log(JSON.stringify({ wrote: "data/audit/metrics.json", counters: r.counters }, null, 2));
}
