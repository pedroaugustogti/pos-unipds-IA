/**
 * Audit MCP → ecommerce_obs.process_events (append-only).
 */
import pg from "pg";

const { Pool } = pg;

/**
 * @param {{
 *   host: string,
 *   port: number,
 *   database: string,
 *   user: string,
 *   password: string,
 *   ssl?: boolean|object,
 * }} obsPg
 */
export function createAuditor(obsPg) {
  if (!obsPg?.host) {
    return function audit() {
      /* no-op */
    };
  }

  const pool = new Pool({
    host: obsPg.host,
    port: Number(obsPg.port),
    database: obsPg.database,
    user: obsPg.user,
    password: obsPg.password,
    ssl: obsPg.ssl || false,
    max: 2,
  });

  return function audit(event) {
    const tool = event?.tool ? String(event.tool) : null;
    const phase = tool ? `tool.${tool}` : String(event?.phase || "event");
    const correlationId =
      event?.email_id ||
      event?.key ||
      event?.order_id ||
      event?.correlationId ||
      null;
    const payload = { ...event };
    delete payload.tool;
    delete payload.phase;

    void pool
      .query(
        `INSERT INTO process_events
           (email_id, ts, service, phase, level, duration_ms, correlation_id, payload)
         VALUES
           (
             CASE
               WHEN $1::text ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
               THEN $1::uuid
               ELSE NULL
             END,
             now(),
             'mcp',
             $2,
             'info',
             $3,
             $4,
             $5::jsonb
           )`,
        [
          event?.email_id || null,
          phase,
          event?.durationMs ?? null,
          correlationId != null ? String(correlationId) : null,
          JSON.stringify(payload),
        ],
      )
      .catch((err) => {
        console.error(
          JSON.stringify({
            ts: new Date().toISOString(),
            level: "error",
            service: "mcp",
            phase: "audit_persist",
            error: String(err?.message || err),
          }),
        );
      });
  };
}
