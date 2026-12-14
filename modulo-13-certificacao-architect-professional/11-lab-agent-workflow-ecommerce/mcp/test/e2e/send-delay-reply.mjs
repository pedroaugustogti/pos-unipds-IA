#!/usr/bin/env node
/**
 * Envia resposta de atraso (MCP sendSupportEmail) e marca RESOLVED.
 * Uso: node mcp/test/e2e/send-delay-reply.mjs <emailId> <orderNumber>
 */
import { readFile } from "node:fs/promises";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import pg from "pg";
import { sendSupportEmail } from "../../src/domain/email-dispatch.mjs";

const labRoot = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");
const emailId = process.argv[2];
const orderNumber = process.argv[3] || "10002";
if (!emailId) {
  console.error("usage: send-delay-reply.mjs <emailId> [orderNumber]");
  process.exit(1);
}

const mcp = JSON.parse(await readFile(resolve(labRoot, "config/mcp.json"), "utf8"));
const infra = JSON.parse(await readFile(resolve(labRoot, "config/infra.json"), "utf8"));

const subject = `Re: [E2E-DELAY] Atraso na entrega pedido ${orderNumber}`;
const body = `Olá Pedro,

Obrigado pelo contato sobre o pedido ${orderNumber}.

Consultamos o pedido no sistema:
- Status do pedido: novo / aguardando fulfillment
- Envio: ainda pendente (sem código de rastreio no momento)
- Pagamento: na entrega (COD) — nada foi cobrado antecipadamente
- SLA de entrega do lab: ${mcp.support?.deliverySlaDays ?? 7} dias a partir da compra

Avaliação: o pedido ainda está dentro do prazo (awaiting_fulfillment; overdue=false). Assim que for despachado, o código de rastreio será enviado por e-mail.

Se passar do SLA sem atualização, responda este fio que reavaliamos (escala de fulfillment ou opções de cancelamento/reembolso, se elegível).

Atenciosamente,
Suporte Acme Commerce
`;

const emailSend = {
  ...mcp.emailSend,
  outboxDir: resolve(labRoot, String(mcp.emailSend.outboxDir || "data/outbox")),
};

const result = await sendSupportEmail({
  to: "pedroaugusto.gti@gmail.com",
  subject,
  body,
  email_id: emailId,
  idempotency_key: `delay-reply-${emailId}`,
  emailSend,
  inboxPostgres: {
    host: infra.postgres.host,
    port: infra.postgres.port,
    user: infra.postgres.user,
    password: infra.postgres.password,
    database: infra.postgres.database,
    ssl: infra.postgres.ssl === true ? { rejectUnauthorized: false } : false,
  },
});

if (result?.error) {
  console.error(JSON.stringify(result, null, 2));
  process.exit(1);
}

const cs = `postgresql://${infra.postgres.user}:${infra.postgres.password}@${infra.postgres.host}:${infra.postgres.port}/${infra.postgres.database}`;
const c = new pg.Client({ connectionString: cs });
await c.connect();
await c.query(`UPDATE emails SET status = 'RESOLVED' WHERE id = $1`, [emailId]);
const triage = await c.query(
  `SELECT id, brief FROM email_triage_runs WHERE email_id = $1 ORDER BY id DESC LIMIT 1`,
  [emailId],
);
if (triage.rowCount) {
  const brief = triage.rows[0].brief || {};
  brief.route = {
    ...(brief.route || {}),
    sendEmailOk: true,
    resolved: true,
    replySubject: subject,
    replyBody: body,
    sendResult: {
      status: result.status,
      provider: result.provider,
      message_id: result.message_id,
      replayed: result.replayed || false,
    },
  };
  brief.status = "RESOLVED";
  await c.query(`UPDATE email_triage_runs SET brief = $2::jsonb WHERE id = $1`, [
    triage.rows[0].id,
    JSON.stringify(brief),
  ]);
}
await c.end();

console.log(
  JSON.stringify(
    {
      ok: true,
      emailId,
      status: "RESOLVED",
      send: {
        status: result.status,
        provider: result.provider,
        message_id: result.message_id,
        replayed: result.replayed || false,
      },
      subject,
      body,
    },
    null,
    2,
  ),
);
