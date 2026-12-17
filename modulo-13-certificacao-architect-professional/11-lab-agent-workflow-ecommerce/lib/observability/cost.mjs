/**
 * Custo estimado por turn a partir de config/models.json (tabela de preços versionada).
 * Estimativa, não faturamento. Modelo desconhecido → custo null (nunca zero silencioso).
 */
import { readFileSync } from "node:fs";
import { resolve } from "node:path";

/** @param {string} root */
export function loadPricing(root) {
  const cfg = JSON.parse(readFileSync(resolve(root, "config/models.json"), "utf8"));
  return cfg.pricing ?? { models: {} };
}

/**
 * Resolve o modelo da tabela: aceita id exato, prefixo (ex.: claude-haiku-5-5-20260101) ou alias.
 * @param {{ models: Record<string, object> }} pricing
 * @param {string} model
 */
export function findModelPricing(pricing, model) {
  const id = String(model ?? "");
  if (pricing.models[id]) return { id, rates: pricing.models[id] };
  const key = Object.keys(pricing.models).find((k) => id.startsWith(k));
  return key ? { id: key, rates: pricing.models[key] } : null;
}

/**
 * @param {object} pricing  bloco `pricing` de config/models.json
 * @param {string} model
 * @param {{ input_tokens?: number, output_tokens?: number, cache_read_input_tokens?: number, cache_creation_input_tokens?: number }} usage
 * @returns {{ cost_usd: number|null, tier: string|null, priced_model: string|null }}
 */
export function turnCost(pricing, model, usage = {}) {
  const found = findModelPricing(pricing, model);
  if (!found) return { cost_usd: null, tier: null, priced_model: null };
  const u = {
    input: Number(usage.input_tokens ?? 0),
    output: Number(usage.output_tokens ?? 0),
    cache_read: Number(usage.cache_read_input_tokens ?? 0),
    cache_write: Number(usage.cache_creation_input_tokens ?? 0),
  };
  const promptTokens = u.input + u.cache_read + u.cache_write;
  let rates = found.rates;
  let tier = "standard";
  if (rates.over_threshold && promptTokens > rates.over_threshold.prompt_tokens_gt) {
    rates = { ...rates, ...rates.over_threshold };
    tier = "over_threshold";
  }
  const perTok = (mtok) => (Number(mtok) || 0) / 1_000_000;
  const cost =
    u.input * perTok(rates.input) +
    u.output * perTok(rates.output) +
    u.cache_read * perTok(rates.cache_read) +
    u.cache_write * perTok(rates.cache_write_5m);
  return { cost_usd: Number(cost.toFixed(8)), tier, priced_model: found.id };
}
