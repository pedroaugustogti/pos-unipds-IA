import { appendFile, mkdir } from "node:fs/promises";
import { dirname } from "node:path";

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
    const entry = {
      ts,
      level,
      service,
      ...fields,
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
          payload: fields,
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
