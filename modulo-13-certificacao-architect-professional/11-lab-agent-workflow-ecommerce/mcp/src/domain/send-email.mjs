/**
 * Envio de e-mail de suporte (idempotente + outbox/audit).
 * Política: suporte NUNCA inicia fio — só responde inbound real do cliente.
 */
import { createHash } from "node:crypto";
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { join } from "node:path";
import pg from "pg";
import { sendViaCloudflare } from "../adapters/email/cloudflare-sender.mjs";
import { sendViaFile } from "../adapters/email/file-sender.mjs";
import { sendViaWrangler } from "../adapters/email/wrangler-sender.mjs";
import {
  extractFromAddress,
  extractMessageId,
  extractSubject,
  isLiveInbound,
  isSyntheticInbound,
  replySubject,
} from "../lib/inbound-email.mjs";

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
  let {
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

  // Reply-only: exige inbound persistido + Message-ID para threading.
  if (!email_id) {
    return {
      error:
        "send_email exige email_id do inbound: suporte só responde e-mails do cliente (nunca inicia o fio)",
    };
  }
  if (!inboxPostgres) {
    return { error: "inboxPostgres obrigatório para validar reply-only" };
  }

  const pool = getInboxPool(inboxPostgres);
  const inboundRes = await pool.query(
    `SELECT id, content, content_extract, source_kv_id
     FROM emails WHERE id = $1::uuid LIMIT 1`,
    [email_id],
  );
  const inbound = inboundRes.rows[0];
  if (!inbound) {
    return { error: `inbound email_id não encontrado: ${email_id}` };
  }

  const inboundRaw = String(inbound.content || "");
  const inboundMsgId = extractMessageId(inboundRaw);
  const inboundFrom = extractFromAddress(inboundRaw);
  const inboundSubject = extractSubject(inboundRaw);

  if (!inboundMsgId) {
    return {
      error:
        "inbound sem Message-ID — impossível responder (In-Reply-To). Cliente precisa enviar e-mail real.",
    };
  }

  const live = isLiveInbound(inboundRaw);
  const synthetic = isSyntheticInbound(inboundRaw);
  const provider = String(emailSend.provider || "file");
  const liveProvider = provider === "wrangler" || provider === "cloudflare";

  if (liveProvider && (synthetic || !live)) {
    return {
      error:
        "suporte não envia e-mail inicial: o inbound é sintético/inject. O cliente deve enviar de verdade para suporte@ (Gmail → Email Routing) antes da resposta ao vivo.",
      code: "REPLY_REQUIRES_LIVE_INBOUND",
      synthetic,
      live,
      source_kv_id: inbound.source_kv_id || null,
    };
  }

  if (inboundFrom && to.toLowerCase() !== inboundFrom) {
    return {
      error: `to (${to}) deve ser o From do inbound (${inboundFrom}) — só reply ao remetente`,
    };
  }

  in_reply_to = in_reply_to || inboundMsgId;
  subject = replySubject(inboundSubject, subject);
  to = inboundFrom || to;

  const key = args.idempotency_key || sendKey({ to, subject, body, email_id });
  const outboxDir = emailSend.outboxDir;
  const existing = await loadIdempotency(outboxDir, key);
  if (existing) {
    return { ...existing, replayed: true, idempotency_key: key };
  }

  const headers = {
    "In-Reply-To": in_reply_to,
    References: in_reply_to,
    "X-Lab-Email-Id": email_id,
  };

  const base = {
    from: emailSend.from,
    fromName: emailSend.fromName || undefined,
    to,
    subject,
    text: body,
    html: html || undefined,
    replyTo: reply_to || emailSend.replyTo || undefined,
    headers,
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
  try {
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

  const result = {
    status: delivery.provider === "file" ? "queued_local" : "sent",
    idempotency_key: key,
    replayed: false,
    from: emailSend.from,
    to,
    subject,
    email_id: email_id || null,
    in_reply_to,
    reply_id: replyRow?.id || null,
    reply_only: true,
    live_inbound: live,
    ...delivery,
  };

  await saveIdempotency(outboxDir, key, result);
  return result;
}

export { sendKey };
