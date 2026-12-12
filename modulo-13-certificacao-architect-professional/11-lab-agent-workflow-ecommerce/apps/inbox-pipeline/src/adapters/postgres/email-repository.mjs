import pg from "pg";
import { extractReadableEmailText } from "../../domain/classify.mjs";

const { Client } = pg;

function mapEmail(row) {
  if (!row) return null;
  return {
    id: row.id,
    content: row.content,
    contentExtract: row.content_extract,
    status: row.status,
    queued: row.queued,
    queuedAt: row.queued_at,
    consumedAt: row.consumed_at,
    retryCount: row.retry_count ?? 0,
    sourceKvId: row.source_kv_id,
    createdAt: row.created_at,
  };
}

/**
 * @param {string} connectionString
 */
export function createEmailRepository(connectionString) {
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

    async insertPending({ content, sourceKvId, contentExtract }) {
      await ensure();
      const extract =
        contentExtract ?? extractReadableEmailText(content);
      const res = await client.query(
        `INSERT INTO emails (content, content_extract, status, source_kv_id)
         VALUES ($1, $2, 'PENDING', $3)
         RETURNING *`,
        [content, extract, sourceKvId],
      );
      return mapEmail(res.rows[0]);
    },

    async findBySourceKvId(sourceKvId) {
      await ensure();
      const res = await client.query(
        `SELECT * FROM emails WHERE source_kv_id = $1 LIMIT 1`,
        [sourceKvId],
      );
      return mapEmail(res.rows[0]);
    },

    async markQueued(id) {
      await ensure();
      await client.query(
        `UPDATE emails
         SET queued = TRUE, queued_at = now()
         WHERE id = $1`,
        [id],
      );
    },

    async markConsumed(id) {
      await ensure();
      await client.query(
        `UPDATE emails
         SET consumed_at = now(), status = 'IN_PROCESS'
         WHERE id = $1`,
        [id],
      );
    },

    async updateStatus(id, status) {
      await ensure();
      await client.query(`UPDATE emails SET status = $2 WHERE id = $1`, [
        id,
        status,
      ]);
    },

    async incrementRetry(id) {
      await ensure();
      const res = await client.query(
        `UPDATE emails
         SET retry_count = retry_count + 1
         WHERE id = $1
         RETURNING retry_count`,
        [id],
      );
      return res.rows[0]?.retry_count ?? 0;
    },

    async loadHistory(id) {
      await ensure();
      const emailRes = await client.query(
        `SELECT * FROM emails WHERE id = $1`,
        [id],
      );
      if (!emailRes.rowCount) return null;
      const email = mapEmail(emailRes.rows[0]);
      const repliesRes = await client.query(
        `SELECT id, email_id, content, created_at
         FROM email_replies
         WHERE email_id = $1
         ORDER BY created_at ASC`,
        [id],
      );
      const replies = repliesRes.rows.map((r) => ({
        id: r.id,
        emailId: r.email_id,
        content: r.content,
        createdAt: r.created_at,
      }));
      return { email, replies };
    },

    async saveTriageBrief(emailId, brief) {
      await ensure();
      await client.query(
        `INSERT INTO email_triage_runs (email_id, brief)
         VALUES ($1, $2::jsonb)`,
        [emailId, JSON.stringify(brief)],
      );
    },

    async listUnqueued() {
      await ensure();
      const res = await client.query(
        `SELECT * FROM emails
         WHERE queued = FALSE AND status = 'PENDING'
         ORDER BY created_at ASC`,
      );
      return res.rows.map(mapEmail);
    },
  };
}
