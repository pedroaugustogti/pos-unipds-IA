/**
 * Idempotência para tool de reembolso (CCAR-P D3 · skill 3.8).
 *
 * Problema: retry após timeout PÓS-execução reexecuta o side effect → reembolso duplicado.
 * Solução: idempotency key gerada UMA vez por intenção, persistida no serviço de pagamentos
 * (key → request_hash + status + response); replay devolve o resultado original.
 *
 * Interfaces mínimas (`Store`, `PaymentsGateway`) para permitir plug de Postgres/Redis.
 */
import { createHash } from "node:crypto";

// ---------- Tipos ----------
export interface RefundRequest {
  orderId: string;
  amountCents: number;
  reasonId: string;
}
export interface RefundResult {
  refundId: string;
  status: "succeeded";
  amountCents: number;
}
type Record_ =
  | { state: "in_progress"; requestHash: string; createdAt: number }
  | { state: "done"; requestHash: string; response: RefundResult; createdAt: number };

/** Store atômico. Postgres: INSERT ... ON CONFLICT DO NOTHING (PK = key). Redis: SET key val NX EX ttl. */
export interface Store {
  putIfAbsent(key: string, rec: Record_, ttlSec: number): Promise<boolean>; // true se criou
  get(key: string): Promise<Record_ | undefined>;
  set(key: string, rec: Record_, ttlSec: number): Promise<void>;
  delete(key: string): Promise<void>;
}
export interface PaymentsGateway {
  refund(req: RefundRequest): Promise<RefundResult>; // side effect real
}

export class IdempotencyConflict extends Error {
  constructor(public readonly kind: "payload_mismatch" | "in_progress") {
    super(kind);
  }
}

// ---------- Chave: determinística da intenção, gerada 1x ----------
export function refundKey(r: RefundRequest): string {
  return "refund:" + createHash("sha256").update(`${r.orderId}|${r.reasonId}|${r.amountCents}`).digest("hex");
}
const hashReq = (r: RefundRequest) => createHash("sha256").update(JSON.stringify(r)).digest("hex");

// ---------- Lado SERVIDOR (serviço de pagamentos / camada da tool) ----------
const TTL_SEC = 60 * 60 * 24;

export async function refundIdempotent(
  store: Store,
  gateway: PaymentsGateway,
  key: string,
  req: RefundRequest,
): Promise<RefundResult & { replayed: boolean }> {
  const requestHash = hashReq(req);
  const created = await store.putIfAbsent(key, { state: "in_progress", requestHash, createdAt: Date.now() }, TTL_SEC);

  if (!created) {
    const existing = await store.get(key);
    if (!existing) throw new IdempotencyConflict("in_progress"); // expirou entre chamadas; cliente refaz
    if (existing.requestHash !== requestHash) throw new IdempotencyConflict("payload_mismatch"); // mesma key, outro payload
    if (existing.state === "in_progress") throw new IdempotencyConflict("in_progress"); // concorrência: 409 → cliente espera/retenta
    return { ...existing.response, replayed: true }; // resultado ORIGINAL, sem reexecutar
  }

  try {
    const response = await gateway.refund(req);
    await store.set(key, { state: "done", requestHash, response, createdAt: Date.now() }, TTL_SEC);
    return { ...response, replayed: false };
  } catch (e) {
    // Falha determinística/antes de executar: libera a key para retry legítimo.
    // Se o gateway tiver resultado DESCONHECIDO (timeout), NÃO delete: consulte status no gateway antes.
    await store.delete(key);
    throw e;
  }
}

// ---------- Lado CLIENTE (wrapper de tool chamado pelo agente) ----------
export interface RetryOpts { maxAttempts: number; baseMs: number; capMs: number; deadlineMs: number }

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
const fullJitter = (attempt: number, o: RetryOpts) => Math.random() * Math.min(o.capMs, o.baseMs * 2 ** attempt);

const isTransient = (e: unknown): boolean => {
  if (e instanceof IdempotencyConflict) return e.kind === "in_progress";
  const status = (e as { status?: number }).status;
  return status === undefined /* timeout/rede */ || status === 429 || status >= 500;
};

export async function issueRefundTool(
  call: (key: string, req: RefundRequest) => Promise<RefundResult & { replayed: boolean }>,
  req: RefundRequest,
  opts: RetryOpts = { maxAttempts: 4, baseMs: 200, capMs: 4000, deadlineMs: 20_000 },
) {
  const key = refundKey(req); // UMA vez; reusada em TODOS os retries (e em fallback de rota)
  const start = Date.now();

  for (let attempt = 0; ; attempt++) {
    try {
      return await call(key, req);
    } catch (e) {
      const last = attempt + 1 >= opts.maxAttempts || Date.now() - start > opts.deadlineMs;
      if (!isTransient(e) || last) throw e;
      await sleep(fullJitter(attempt, opts)); // TODO: respeitar header retry-after se presente
    }
  }
}

// ---------- Resposta ao modelo: estado explícito ----------
export function toToolResult(r: RefundResult & { replayed: boolean }) {
  return {
    content: JSON.stringify({
      status: r.replayed ? "already_processed" : "succeeded",
      refund_id: r.refundId,
      amount_cents: r.amountCents,
    }),
  };
}
