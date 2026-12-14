/**
 * Envio de e-mail (templates HTML + reply-only para suporte).
 * - purchase-confirmation: outbound (checkout)
 * - support-*: reply-only (exige inbound live)
 */
import { createHash } from "node:crypto";
import { tmpdir } from "node:os";
import { join } from "node:path";
import pg from "pg";
import { sendViaCloudflare } from "../adapters/email/cloudflare-sender.mjs";
import { sendViaFile } from "../adapters/email/file-sender.mjs";
import { sendViaWrangler } from "../adapters/email/wrangler-sender.mjs";
import {
  loadSendIdempotency,
  saveSendIdempotency,
} from "../db/idempotency.mjs";
import {
  buildReplyReferences,
  extractFromAddress,
  extractMessageId,
  extractSubject,
  isLiveInbound,
  isSyntheticInbound,
  normalizeMessageId,
  replySubject,
  stripReplyPrefixes,
} from "../lib/email-inbound.mjs";
import { humanizeEmailTemplateVars } from "../lib/email-labels.mjs";
import {
  listEmailTemplates,
  renderEmailTemplate,
} from "../lib/email-template.mjs";

const { Pool } = pg;

/** @type {import('pg').Pool | null} */
let inboxPool = null;

const OUTBOUND_TEMPLATES = new Set([
  "purchase-confirmation",
  "shipment-shipped",
  "shipment-delivered",
  "shipment-canceled",
  "payment-identified",
  "payment-refunded",
]);
const REPLY_TEMPLATES = new Set([
  "support-refund",
  "support-delivery",
  "support-payment",
]);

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

function sendKey({ to, subject, body, email_id, template }) {
  return (
    "send-" +
    createHash("sha256")
      .update(
        `${to}|${subject}|${body}|${email_id || ""}|${template || ""}`,
      )
      .digest("hex")
      .slice(0, 24)
  );
}

/** Fallback file provider: tmp OS (não usa data/). */
function resolveFileOutboxDir(emailSend) {
  return (
    emailSend.outboxDir || join(tmpdir(), "lab-email-outbox")
  );
}

/**
 * @param {string} html
 */
function htmlToPlainText(html) {
  return String(html || "")
    .replace(/<head[\s\S]*?<\/head>/gi, " ")
    .replace(/<style[\s\S]*?<\/style>/gi, " ")
    .replace(/<script[\s\S]*?<\/script>/gi, " ")
    .replace(/<title[\s\S]*?<\/title>/gi, " ")
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<\/p>/gi, "\n\n")
    .replace(/<\/tr>/gi, "\n")
    .replace(/<\/div>/gi, "\n")
    .replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/[ \t]+\n/g, "\n")
    .replace(/\n{3,}/g, "\n\n")
    .replace(/[ \t]{2,}/g, " ")
    .trim();
}

/**
 * @param {{
 *   to: string,
 *   subject: string,
 *   text: string,
 *   html?: string,
 *   replyTo?: string,
 *   headers?: Record<string, string>,
 *   emailSend: object,
 * }} opts
 */
async function deliverEmail(opts) {
  const { emailSend } = opts;
  const outboxDir = resolveFileOutboxDir(emailSend);
  const base = {
    from: emailSend.from,
    fromName: emailSend.fromName || undefined,
    to: opts.to,
    subject: opts.subject,
    text: opts.text,
    html: opts.html || undefined,
    replyTo: opts.replyTo || emailSend.replyTo || undefined,
    headers: opts.headers,
  };

  if (emailSend.provider === "file") {
    return sendViaFile({ ...base, outboxDir, reason: "provider=file" });
  }

  if (emailSend.provider === "cloudflare") {
    try {
      if (emailSend.token && emailSend.accountId) {
        return await sendViaCloudflare({
          ...base,
          apiBaseUrl: emailSend.apiBaseUrl,
          accountId: emailSend.accountId,
          token: emailSend.token,
        });
      }
      throw Object.assign(new Error("token/accountId ausente"), {
        code: "NO_TOKEN",
      });
    } catch (restErr) {
      try {
        const delivery = await sendViaWrangler({
          ...base,
          cwd: emailSend.wranglerCwd,
        });
        delivery.fallback = true;
        delivery.fallback_reason = `rest→wrangler: ${String(restErr.message || restErr)}`;
        return delivery;
      } catch (wranglerErr) {
        if (!emailSend.fallbackToFile) throw wranglerErr;
        const fallbackReason = `rest: ${String(restErr.message || restErr)}; wrangler: ${String(wranglerErr.message || wranglerErr)}`;
        const delivery = await sendViaFile({
          ...base,
          outboxDir,
          reason: fallbackReason,
        });
        delivery.fallback = true;
        delivery.fallback_reason = fallbackReason;
        return delivery;
      }
    }
  }

  if (emailSend.provider === "wrangler") {
    try {
      return await sendViaWrangler({
        ...base,
        cwd: emailSend.wranglerCwd,
      });
    } catch (e) {
      if (!emailSend.fallbackToFile) throw e;
      const fallbackReason = String(e.message || e);
      const delivery = await sendViaFile({
        ...base,
        outboxDir,
        reason: fallbackReason,
      });
      delivery.fallback = true;
      delivery.fallback_reason = fallbackReason;
      return delivery;
    }
  }

  throw new Error(`emailSend.provider inválido: ${emailSend.provider}`);
}

/**
 * Resolve subject/body/html a partir de template opcional.
 * @param {{
 *   template?: string|null,
 *   template_vars?: Record<string, unknown>|null,
 *   subject?: string|null,
 *   body?: string|null,
 *   html?: string|null,
 * }} input
 */
/** Campos obrigatórios no box do HTML (evita Status/Valor/Motivo/Caso vazios). */
const REQUIRED_SUPPORT_VARS = {
  "support-refund": [
    "refund_status",
    "refund_amount",
    "refund_reason",
    "case_id",
    "order_number",
  ],
  "support-delivery": ["case_id", "order_number"],
  "support-payment": [
    "payment_status",
    "payment_amount",
    "case_id",
    "order_number",
  ],
};

/**
 * @param {string} template
 * @param {Record<string, unknown>} vars
 */
function missingRequiredVars(template, vars) {
  const required = REQUIRED_SUPPORT_VARS[template];
  if (!required) return [];
  return required.filter((k) => {
    const v = vars?.[k];
    return v == null || String(v).trim() === "";
  });
}

async function resolveTemplatedContent(input) {
  const template = input.template ? String(input.template).trim() : null;
  if (!template) {
    if (!input.subject || !input.body) {
      return { error: "subject e body são obrigatórios sem template" };
    }
    return {
      template: null,
      subject: String(input.subject),
      body: String(input.body),
      html: input.html ? String(input.html) : undefined,
    };
  }

  if (!listEmailTemplates().includes(template)) {
    return {
      error: `template inválido: ${template}. Use: ${listEmailTemplates().join(", ")}`,
    };
  }

  const rawVars = {
    store_name: "Acme Commerce",
    support_email: "suporte@guardiaofamilia.com.br",
    ...(input.template_vars || {}),
  };
  const missing = missingRequiredVars(template, rawVars);
  if (missing.length) {
    return {
      error: `template ${template} exige template_vars: ${missing.join(", ")}`,
    };
  }

  const vars = humanizeEmailTemplateVars(rawVars);
  const rendered = await renderEmailTemplate(template, vars);
  const subject = input.subject
    ? String(input.subject)
    : rendered.subject;
  const html = input.html ? String(input.html) : rendered.html;
  const body = input.body ? String(input.body) : htmlToPlainText(html);

  return { template, subject, body, html, vars };
}

/**
 * @param {{
 *   to: string,
 *   subject?: string,
 *   body?: string,
 *   html?: string,
 *   template?: string,
 *   template_vars?: Record<string, unknown>,
 *   reply_to?: string,
 *   email_id?: string,
 *   in_reply_to?: string,
 *   idempotency_key?: string,
 *   emailSend: object,
 *   inboxPostgres?: object,
 *   allow_outbound?: boolean,
 * }} args
 */
export async function sendSupportEmail(args) {
  const emailSend = args.emailSend;
  if (!emailSend?.from) {
    return { error: "config/mcp.json emailSend.from obrigatório" };
  }
  if (!args.to) {
    return { error: "to é obrigatório" };
  }

  const resolved = await resolveTemplatedContent({
    template: args.template,
    template_vars: args.template_vars,
    subject: args.subject,
    body: args.body,
    html: args.html,
  });
  if (resolved.error) return { error: resolved.error };

  let { subject, body, html, template } = resolved;
  let to = String(args.to).toLowerCase();
  let in_reply_to = args.in_reply_to || null;
  let email_id = args.email_id || null;

  const isOutboundTemplate = template && OUTBOUND_TEMPLATES.has(template);
  const allowOutbound =
    args.allow_outbound === true || Boolean(isOutboundTemplate);

  /** @type {import('pg').Pool | null} */
  let pool = null;
  let live = false;
  let synthetic = false;
  /** @type {string|null} */
  let referencesHeader = null;
  /** @type {string|null} */
  let threadTopic = null;

  if (!allowOutbound) {
    // Reply-only (suporte)
    if (!email_id) {
      return {
        error:
          "send_email (suporte) exige email_id do inbound — nunca inicia o fio. Use template purchase-confirmation para outbound de checkout.",
      };
    }
    if (!args.inboxPostgres) {
      return { error: "inboxPostgres obrigatório para validar reply-only" };
    }

    pool = getInboxPool(args.inboxPostgres);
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

    live = isLiveInbound(inboundRaw);
    synthetic = isSyntheticInbound(inboundRaw);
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

    if (inboundFrom && to !== inboundFrom) {
      return {
        error: `to (${to}) deve ser o From do inbound (${inboundFrom}) — só reply ao remetente`,
      };
    }

    // Reply-only: subject + thread headers SEMPRE do inbound (não do template).
    in_reply_to = normalizeMessageId(in_reply_to || inboundMsgId);
    referencesHeader = buildReplyReferences(inboundRaw, inboundMsgId);
    subject = replySubject(inboundSubject, null);
    threadTopic = stripReplyPrefixes(inboundSubject) || null;
    to = inboundFrom || to;
  }

  if (!args.inboxPostgres) {
    return { error: "inboxPostgres obrigatório para idempotência de envio" };
  }
  pool = pool || getInboxPool(args.inboxPostgres);

  const key =
    args.idempotency_key ||
    sendKey({ to, subject, body, email_id, template });
  const existing = await loadSendIdempotency(pool, key);
  if (existing) {
    return { ...existing, replayed: true, idempotency_key: key };
  }

  /** @type {Record<string, string>} */
  const headers = {};
  if (in_reply_to) {
    headers["In-Reply-To"] = in_reply_to;
    headers.References = referencesHeader || in_reply_to;
  }
  if (threadTopic) headers["Thread-Topic"] = threadTopic;
  if (email_id) headers["X-Lab-Email-Id"] = email_id;
  if (template) headers["X-Lab-Email-Template"] = template;

  let delivery;
  try {
    delivery = await deliverEmail({
      to,
      subject,
      text: body,
      html,
      replyTo: args.reply_to,
      headers: Object.keys(headers).length ? headers : undefined,
      emailSend,
    });
  } catch (e) {
    return { error: String(e?.message || e) };
  }

  let replyRow = null;
  if (email_id && args.inboxPostgres) {
    try {
      pool = pool || getInboxPool(args.inboxPostgres);
      const insert = await pool.query(
        `INSERT INTO email_replies (email_id, content)
         VALUES ($1::uuid, $2)
         RETURNING id, created_at`,
        [email_id, body],
      );
      replyRow = insert.rows[0] || null;
    } catch (e) {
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
    template: template || null,
    email_id: email_id || null,
    in_reply_to: in_reply_to || null,
    reply_id: replyRow?.id || null,
    reply_only: !allowOutbound,
    live_inbound: live,
    outbound: allowOutbound,
    ...delivery,
  };

  await saveSendIdempotency(pool, key, result);
  return result;
}

/**
 * Atalho tipado para confirmação de compra (EverShop order_placed).
 * @param {{
 *   to: string,
 *   template_vars: Record<string, unknown>,
 *   emailSend: object,
 *   idempotency_key?: string,
 * }} args
 */
export async function sendPurchaseConfirmationEmail(args) {
  return sendSupportEmail({
    to: args.to,
    template: "purchase-confirmation",
    template_vars: args.template_vars,
    allow_outbound: true,
    idempotency_key:
      args.idempotency_key ||
      `purchase:${args.template_vars?.order_number || args.to}`,
    emailSend: args.emailSend,
    inboxPostgres: args.inboxPostgres,
  });
}
