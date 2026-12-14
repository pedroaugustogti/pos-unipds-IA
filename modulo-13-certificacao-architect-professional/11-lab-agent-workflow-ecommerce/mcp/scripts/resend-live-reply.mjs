#!/usr/bin/env node
/**
 * Reenvia reply ao vivo para um inbound real (após falha wrangler/fallback file).
 * Ops: reenvio de reply após falha/fallback.
 * Uso: node mcp/scripts/resend-live-reply.mjs <emailId>
 */
import { readFile, unlink } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import pg from "pg";
import { sendSupportEmail } from "../src/domain/email-dispatch.mjs";
import {
  extractFromAddress,
  extractMessageId,
  extractSubject,
  isLiveInbound,
  replySubject,
} from "../src/lib/email-inbound.mjs";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../..");
const emailId = process.argv[2];
if (!emailId) {
  console.error("usage: resend-live-reply.mjs <emailId>");
  process.exit(1);
}

const mcp = JSON.parse(await readFile(join(labRoot, "config/mcp.json"), "utf8"));
const infra = JSON.parse(await readFile(join(labRoot, "config/infra.json"), "utf8"));
const inboxPg = {
  host: infra.postgres.host,
  port: infra.postgres.port,
  user: infra.postgres.user,
  password: infra.postgres.password,
  database: infra.postgres.database,
  ssl: false,
};

const c = new pg.Client({
  connectionString: `postgresql://${inboxPg.user}:${inboxPg.password}@${inboxPg.host}:${inboxPg.port}/${inboxPg.database}`,
});
await c.connect();
const row = (
  await c.query(`SELECT content FROM emails WHERE id = $1::uuid`, [emailId])
).rows[0];
if (!row) {
  console.error("email not found");
  process.exit(1);
}
if (!isLiveInbound(row.content)) {
  console.error("inbound não é live — recusado");
  process.exit(1);
}

const replyRow = (
  await c.query(
    `SELECT content FROM email_replies WHERE email_id = $1::uuid ORDER BY created_at DESC LIMIT 1`,
    [emailId],
  )
).rows[0];
const body =
  replyRow?.content ||
  `Olá,

Recebemos seu contato e estamos acompanhando o pedido.

Atenciosamente,
Suporte Acme Commerce
`;

const to = extractFromAddress(row.content);
const subject = replySubject(extractSubject(row.content));
const in_reply_to = extractMessageId(row.content);
const idem = `reply-${emailId}`;

// limpa idempotência do fallback file
const outboxDir = join(labRoot, String(mcp.emailSend.outboxDir || "data/outbox"));
await unlink(join(outboxDir, `.idempotency-${idem}.json`)).catch(() => undefined);

const emailSend = {
  ...mcp.emailSend,
  outboxDir,
  wranglerCwd: labRoot,
};

const result = await sendSupportEmail({
  to,
  subject,
  body,
  email_id: emailId,
  in_reply_to,
  idempotency_key: idem,
  emailSend,
  inboxPostgres: inboxPg,
});

if (result?.error) {
  console.error(JSON.stringify(result, null, 2));
  await c.end();
  process.exit(1);
}

await c.query(`UPDATE emails SET status = 'RESOLVED' WHERE id = $1::uuid`, [
  emailId,
]);
const triage = (
  await c.query(
    `SELECT id, brief FROM email_triage_runs WHERE email_id = $1::uuid ORDER BY id DESC LIMIT 1`,
    [emailId],
  )
).rows[0];
if (triage) {
  const brief = triage.brief || {};
  brief.route = {
    ...(brief.route || {}),
    sendEmailOk: result.status === "sent",
    resolved: result.status === "sent",
    sendResult: {
      status: result.status,
      provider: result.provider,
      in_reply_to: result.in_reply_to,
      fallback: result.fallback || false,
    },
  };
  brief.status = result.status === "sent" ? "RESOLVED" : brief.status;
  await c.query(`UPDATE email_triage_runs SET brief = $2::jsonb WHERE id = $1`, [
    triage.id,
    JSON.stringify(brief),
  ]);
}
await c.end();

console.log(
  JSON.stringify(
    {
      ok: result.status === "sent",
      status: result.status,
      provider: result.provider,
      to: result.to,
      subject: result.subject,
      in_reply_to: result.in_reply_to,
      bodyChars: body.length,
      fallback: result.fallback || false,
    },
    null,
    2,
  ),
);
