import pg from "pg";

const { Client } = pg;

const PAYLOAD_DROP = new Set([
  "phase",
  "durationMs",
  "correlationId",
  "error",
  "brief",
]);

function sanitizePayload(fields) {
  const out = {};
  for (const [k, v] of Object.entries(fields || {})) {
    if (PAYLOAD_DROP.has(k)) continue;
    if (k === "content" || k === "raw") continue;
    if (typeof v === "string" && v.length > 500) {
      out[k] = `${v.slice(0, 497)}…`;
      continue;
    }
    out[k] = v;
  }
  if (fields?.error) out.error = String(fields.error).slice(0, 500);
  if (fields?.brief && typeof fields.brief === "object") {
    out.brief = {
      emailId: fields.brief.emailId,
      intent: fields.brief.intent,
      focusKind: fields.brief.focus?.kind,
      focusId: fields.brief.focus?.id,
      replyCount: fields.brief.replyCount,
      ids: fields.brief.ids,
    };
  }
  return out;
}

/**
 * @param {string} connectionString
 */
function isUuid(v) {
  return (
    typeof v === "string" &&
    /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
      v,
    )
  );
}

export function createProcessEventsRepository(connectionString) {
  const client = new Client({ connectionString });
  let connected = false;

  async function ensure() {
    if (!connected) {
      await client.connect();
      connected = true;
    }
  }

  return {
    async connect() {
      await ensure();
    },

    async disconnect() {
      if (connected) {
        await client.end();
        connected = false;
      }
    },

    /**
     * @param {{
     *   emailId?: string|null,
     *   ts?: string|Date,
     *   service: string,
     *   phase: string,
     *   level?: string,
     *   durationMs?: number|null,
     *   correlationId?: string|null,
     *   payload?: object,
     * }} event
     */
    async append(event) {
      await ensure();
      const rawId = event.emailId || event.correlationId || null;
      const emailId = isUuid(rawId) ? rawId : null;
      await client.query(
        `INSERT INTO process_events
           (email_id, ts, service, phase, level, duration_ms, correlation_id, payload)
         VALUES
           ($1::uuid, COALESCE($2::timestamptz, now()), $3, $4, $5, $6, $7, $8::jsonb)`,
        [
          emailId,
          event.ts || null,
          event.service,
          event.phase,
          event.level || "info",
          event.durationMs ?? null,
          event.correlationId || rawId || null,
          JSON.stringify(sanitizePayload(event.payload || {})),
        ],
      );
    },

    async listByEmailId(emailId) {
      await ensure();
      const res = await client.query(
        `SELECT id, email_id, ts, service, phase, level, duration_ms, correlation_id, payload
         FROM process_events
         WHERE email_id = $1::uuid
         ORDER BY ts ASC, id ASC`,
        [emailId],
      );
      return res.rows;
    },
  };
}
