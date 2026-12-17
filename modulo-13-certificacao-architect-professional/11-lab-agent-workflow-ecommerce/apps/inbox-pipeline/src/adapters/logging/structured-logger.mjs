import { appendFile, mkdir } from "node:fs/promises";
import { dirname } from "node:path";
import { redactDeep } from "../../../../../lib/observability/logger.mjs";

/**
 * @param {{
 *   service: string,
 *   auditPath?: string|null,
 *   eventsRepo?: { append: (e: object) => Promise<void> }|null,
 * }} opts
 */
export function createStructuredLogger({
  service,
  auditPath = null,
  eventsRepo = null,
}) {
  async function write(level, fields) {
    const ts = new Date().toISOString();
    // Fase 1 observabilidade: redação de PII/segredos antes de qualquer saída (stdout, audit, Postgres).
    // trace_id = correlationId (um trace por e-mail) quando o chamador não informar um explicitamente.
    const safe = redactDeep(fields ?? {});
    const entry = {
      ts,
      level,
      service,
      trace_id: fields?.trace_id ?? fields?.correlationId ?? null,
      ...safe,
    };
    const line = JSON.stringify(entry);
    if (level === "error") console.error(line);
    else console.log(line);

    if (auditPath) {
      try {
        await mkdir(dirname(auditPath), { recursive: true });
        await appendFile(auditPath, `${line}\n`);
      } catch {
        /* audit best-effort */
      }
    }

    if (eventsRepo && fields?.phase) {
      try {
        await eventsRepo.append({
          emailId: fields.correlationId || fields.emailId || null,
          ts,
          service,
          phase: fields.phase,
          level,
          durationMs: fields.durationMs ?? null,
          correlationId: fields.correlationId || fields.emailId || null,
          payload: safe,
        });
      } catch (err) {
        console.error(
          JSON.stringify({
            ts: new Date().toISOString(),
            level: "error",
            service,
            phase: "obs_persist",
            error: String(err?.message || err),
          }),
        );
      }
    }
  }

  return {
    info: (fields) => write("info", fields),
    warn: (fields) => write("warn", fields),
    error: (fields) => write("error", fields),
  };
}

/**
 * @param {import('../../ports/index.mjs').Logger} logger
 * @param {string} phase
 * @param {() => Promise<T>} fn
 * @param {object} [extra]
 * @template T
 */
export async function withPhase(logger, phase, fn, extra = {}) {
  const t0 = Date.now();
  try {
    const result = await fn();
    await logger.info({
      phase,
      durationMs: Date.now() - t0,
      ...extra,
    });
    return result;
  } catch (err) {
    await logger.error({
      phase,
      durationMs: Date.now() - t0,
      error: String(err?.message || err),
      ...extra,
    });
    throw err;
  }
}
