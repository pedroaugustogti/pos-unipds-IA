/**
 * Envio de e-mail de suporte (idempotente + outbox/audit).
 */
import { createHash } from "node:crypto";
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { join } from "node:path";
import pg from "pg";
import { sendViaCloudflare } from "../adapters/email/cloudflare-sender.mjs";
import { sendViaFile } from "../adapters/email/file-sender.mjs";
import { sendViaWrangler } from "../adapters/email/wrangler-sender.mjs";

const { Pool } = pg;

/** @type {import('pg').Pool | null} */
let inboxPool = null;

function getInboxPool(inboxPg) {
  if (!inboxPool) {
    inboxPool = new Pool({
      host: inboxPg.host,
      port: inboxPg.port,
      user: inboxPg.user,
      password: inboxPg.password,
      database: inboxPg.database,
      ssl: inboxPg.ssl || false,
      max: 2,
    });
  }
  return inboxPool;
}

export async function closeInboxPool() {
  if (inboxPool) {
    await inboxPool.end();
    inboxPool = null;
  }
}

function sendKey({ to, subject, body, email_id }) {
  return (
    "send:" +
    createHash("sha256")
      .update(`${to}|${subject}|${body}|${email_id || ""}`)
      .digest("hex")
      .slice(0, 24)
  );
}

async function loadIdempotency(outboxDir, key) {
  try {
    const raw = await readFile(join(outboxDir, `.idempotency-${key}.json`), "utf8");
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

async function saveIdempotency(outboxDir, key, payload) {
  await mkdir(outboxDir, { recursive: true });
  await writeFile(
    join(outboxDir, `.idempotency-${key}.json`),
    JSON.stringify(payload, null, 2),
    "utf8",
  );
}

/**
 * @param {{
 *   to: string,
 *   subject: string,
 *   body: string,
 *   html?: string,
 *   reply_to?: string,
 *   email_id?: string,
 *   in_reply_to?: string,
 *   idempotency_key?: string,
 *   emailSend: object,
 *   inboxPostgres: object,
 * }} args
 */
export async function sendSupportEmail(args) {
  const {
    to,
    subject,
    body,
    html,
    reply_to,
    email_id,
    in_reply_to,
    emailSend,
    inboxPostgres,
  } = args;

  if (!to || !subject || !body) {
    return { error: "to, subject e body são obrigatórios" };
  }
  if (!emailSend?.from) {
    return { error: "config/mcp.json emailSend.from obrigatório" };
  }

  const key = args.idempotency_key || sendKey({ to, subject, body, email_id });
  const outboxDir = emailSend.outboxDir;
  const existing = await loadIdempotency(outboxDir, key);
  if (existing) {
    return { ...existing, replayed: true, idempotency_key: key };
  }

  const headers = {};
  if (in_reply_to) {
    headers["In-Reply-To"] = in_reply_to;
    headers.References = in_reply_to;
  }
  if (email_id) headers["X-Lab-Email-Id"] = email_id;

  const base = {
    from: emailSend.from,
    fromName: emailSend.fromName || undefined,
    to,
    subject,
    text: body,
    html: html || undefined,
    replyTo: reply_to || emailSend.replyTo || undefined,
    headers: Object.keys(headers).length ? headers : undefined,
  };

  let delivery;
  let fallbackReason = null;

  if (emailSend.provider === "file") {
    delivery = await sendViaFile({
      ...base,
      outboxDir,
      reason: "provider=file",
    });
  } else if (emailSend.provider === "cloudflare") {
    try {
      if (emailSend.token && emailSend.accountId) {
        delivery = await sendViaCloudflare({
          ...base,
          apiBaseUrl: emailSend.apiBaseUrl,
          accountId: emailSend.accountId,
          token: emailSend.token,
        });
      } else {
        throw Object.assign(new Error("token/accountId ausente"), {
          code: "NO_TOKEN",
        });
      }
    } catch (restErr) {
      try {
        delivery = await sendViaWrangler({
          ...base,
          cwd: emailSend.wranglerCwd,
        });
        delivery.fallback = true;
        delivery.fallback_reason = `rest→wrangler: ${String(restErr.message || restErr)}`;
      } catch (wranglerErr) {
        if (!emailSend.fallbackToFile) throw wranglerErr;
        fallbackReason = `rest: ${String(restErr.message || restErr)}; wrangler: ${String(wranglerErr.message || wranglerErr)}`;
        delivery = await sendViaFile({
          ...base,
          outboxDir,
          reason: fallbackReason,
        });
        delivery.fallback = true;
        delivery.fallback_reason = fallbackReason;
      }
    }
  } else if (emailSend.provider === "wrangler") {
    try {
      delivery = await sendViaWrangler({
        ...base,
        cwd: emailSend.wranglerCwd,
      });
    } catch (e) {
      if (!emailSend.fallbackToFile) throw e;
      fallbackReason = String(e.message || e);
      delivery = await sendViaFile({
        ...base,
        outboxDir,
        reason: fallbackReason,
      });
      delivery.fallback = true;
      delivery.fallback_reason = fallbackReason;
    }
  } else {
    return { error: `emailSend.provider inválido: ${emailSend.provider}` };
  }

  let replyRow = null;
  if (email_id && inboxPostgres) {
    try {
      const pool = getInboxPool(inboxPostgres);
      const insert = await pool.query(
        `INSERT INTO email_replies (email_id, content)
         VALUES ($1::uuid, $2)
         RETURNING id, created_at`,
        [email_id, body],
      );
      replyRow = insert.rows[0] || null;
    } catch (e) {
      // não falha o envio se persistência local quebrar
      delivery.reply_persist_error = String(e.message || e);
    }
  }

  const result = {
    status: delivery.provider === "file" ? "queued_local" : "sent",
    idempotency_key: key,
    replayed: false,
    from: emailSend.from,
    to,
    subject,
    email_id: email_id || null,
    reply_id: replyRow?.id || null,
    ...delivery,
  };

  await saveIdempotency(outboxDir, key, result);
  return result;
}

export { sendKey };
