/**
 * Resiliência: backoff exponencial + jitter, respeito a retry-after, throttle de concorrência,
 * circuit breaker e fallback routing (CCAR-P D3 · skill 3.8).
 *
 * Regra: retry só em UMA camada; só erros transitórios; side effects exigem idempotency key,
 * que PERMANECE a mesma ao rotear para o fallback.
 */
import Anthropic from "@anthropic-ai/sdk";

// SDK já faz retry automático — desligue aqui para controlar numa camada só (evita amplificação).
const client = new Anthropic({ maxRetries: 0 });

// ---------- Utilitários ----------
const sleep = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));

export function backoffMs(attempt: number, baseMs = 500, capMs = 20_000): number {
  return Math.random() * Math.min(capMs, baseMs * 2 ** attempt); // full jitter
}

interface HttpErr { status?: number; headers?: Record<string, string> }
const status = (e: unknown) => (e as HttpErr).status;

export const retriable = (e: unknown) => {
  const s = status(e);
  return s === undefined || s === 408 || s === 409 || s === 429 || s === 500 || s === 502 || s === 503 || s === 504 || s === 529;
};

function retryAfterMs(e: unknown): number | undefined {
  const v = (e as HttpErr).headers?.["retry-after"];
  return v ? Math.ceil(Number(v) * 1000) : undefined;
}

// ---------- Semáforo (throttle client-side) ----------
export class Semaphore {
  private q: (() => void)[] = [];
  constructor(private slots: number) {}
  async run<T>(fn: () => Promise<T>): Promise<T> {
    if (this.slots > 0) this.slots--;
    else await new Promise<void>((r) => this.q.push(r));
    try { return await fn(); }
    finally { const next = this.q.shift(); next ? next() : this.slots++; }
  }
}

// ---------- Circuit breaker simples ----------
export class Breaker {
  private fails = 0;
  private openUntil = 0;
  constructor(private threshold = 5, private coolMs = 30_000) {}
  get open() { return Date.now() < this.openUntil; }
  ok() { this.fails = 0; }
  fail() { if (++this.fails >= this.threshold) this.openUntil = Date.now() + this.coolMs; }
}

// ---------- Retry com deadline ----------
export async function withRetry<T>(
  fn: (attempt: number) => Promise<T>,
  { maxAttempts = 4, deadlineMs = 30_000 }: { maxAttempts?: number; deadlineMs?: number } = {},
): Promise<T> {
  const start = Date.now();
  for (let attempt = 0; ; attempt++) {
    try {
      return await fn(attempt);
    } catch (e) {
      const exhausted = attempt + 1 >= maxAttempts || Date.now() - start > deadlineMs;
      if (!retriable(e) || exhausted) throw e;
      await sleep(retryAfterMs(e) ?? backoffMs(attempt));
    }
  }
}

// ---------- Fallback routing ----------
const ROUTES = [
  { name: "primary", model: "claude-sonnet-4-5", breaker: new Breaker() },
  { name: "fallback-smaller", model: "claude-haiku-4-5", breaker: new Breaker() }, // ajuste aos modelos disponíveis
] as const;

const gate = new Semaphore(8); // concorrência máxima p/ respeitar rate limits

export async function createMessageWithFallback(params: Omit<Anthropic.MessageCreateParamsNonStreaming, "model">) {
  let lastErr: unknown;
  for (const route of ROUTES) {
    if (route.breaker.open) continue;
    try {
      const res = await gate.run(() =>
        withRetry(() => client.messages.create({ ...params, model: route.model })),
      );
      route.breaker.ok();
      return { res, route: route.name };
    } catch (e) {
      lastErr = e;
      route.breaker.fail();
      if (!retriable(e)) throw e; // 4xx de validação: não roteia para outro modelo
    }
  }
  throw lastErr ?? new Error("all routes open");
}

// ---------- Side effects: key viaja junto, mesmo em fallback ----------
export async function sideEffectTool<T>(
  routes: Array<(key: string) => Promise<T>>, // ex.: [paymentsEU, paymentsUS]
  intentKey: string,                          // gerada UMA vez (ver idempotency-payments.ts)
): Promise<T> {
  let last: unknown;
  for (const call of routes) {
    try { return await withRetry(() => call(intentKey)); }
    catch (e) { last = e; if (!retriable(e)) throw e; }
  }
  throw last;
}

// ---------- Trabalho NÃO interativo: Batch API (≈50% custo, assíncrono ≤ 24h) ----------
export async function submitBatch(requests: { id: string; params: Anthropic.MessageCreateParamsNonStreaming }[]) {
  return client.messages.batches.create({
    requests: requests.map((r) => ({ custom_id: r.id, params: r.params })),
  });
}
// NÃO use Batch para ações síncronas com side effect (reembolso em tempo real): não resolve duplicidade nem latência.
