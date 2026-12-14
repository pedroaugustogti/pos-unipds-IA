#!/usr/bin/env node
/**
 * Injeta e-mail de atraso na KV (mesmo formato do Worker) + .eml local.
 * Uso: node mcp/test/e2e/inject-delay-email.mjs <runId> <orderNumber>
 */
import { mkdir, writeFile, readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { loadLabEnv } from "../../../lib/load-lab-env.mjs";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../..");
loadLabEnv(labRoot);
const runId = process.argv[2];
const orderNumber = process.argv[3] || "10002";
if (!runId) {
  console.error("usage: inject-delay-email.mjs <runId> [orderNumber]");
  process.exit(1);
}

const token = process.env.CLOUDFLARE_API_TOKEN;
if (!token) throw new Error("CLOUDFLARE_API_TOKEN obrigatório");

const poll = JSON.parse(
  await readFile(join(labRoot, "config", "inbox-poll.json"), "utf8"),
);
const from = "pedroaugusto.gti@gmail.com";
const to = poll.email.acceptTo;
const subject = `[E2E-DELAY] Atraso na entrega pedido ${orderNumber}`;
const body = `Olá suporte,

Meu pedido ${orderNumber} ainda não chegou e gostaria de entender o motivo da demora na entrega.
Já passou o prazo informado no checkout.

Não peço reembolso neste momento — só uma atualização sobre o status do envio e a previsão de entrega.

Cliente: ${from}
E2E_RUN=${runId}
`;

const date = new Date().toUTCString();
const messageId = `<e2e-delay-${runId}@lab.local>`;
const eml = [
  `From: Pedro Augusto <${from}>`,
  `To: ${to}`,
  `Subject: ${subject}`,
  `Date: ${date}`,
  `Message-ID: ${messageId}`,
  `X-Lab-Synthetic: true`,
  `MIME-Version: 1.0`,
  `Content-Type: text/plain; charset="UTF-8"`,
  `Content-Transfer-Encoding: 8bit`,
  ``,
  body,
].join("\r\n");
console.error(
  "[inject] AVISO: e-mail sintético. send_email ao vivo exige inbound real (Gmail → suporte@).",
);

const id = `${Date.now()}-e2edelay${runId}`.slice(0, 48);
const meta = {
  id,
  messageId: messageId.replace(/[<>\s]/g, ""),
  from,
  to,
  subject,
  slug: `e2e-delay-atraso-pedido-${orderNumber}`.slice(0, 48),
  receivedAt: new Date().toISOString(),
  rawSize: Buffer.byteLength(eml),
  synced: false,
};

const accountId = poll.cloudflare.accountId;
const ns = poll.cloudflare.kvNamespaceId;
const api = poll.cloudflare.apiBaseUrl;
const pendingKey = poll.kvKeys.pending;
const metaKey = `${poll.kvKeys.metaPrefix}${id}`;
const rawKey = `${poll.kvKeys.rawPrefix}${id}`;

async function kvPut(key, value) {
  const url = `${api}/accounts/${accountId}/storage/kv/namespaces/${ns}/values/${encodeURIComponent(key)}`;
  const res = await fetch(url, {
    method: "PUT",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "text/plain",
    },
    body: value,
  });
  if (!res.ok) {
    throw new Error(`KV PUT ${key} → ${res.status} ${await res.text()}`);
  }
}

async function kvGet(key) {
  const url = `${api}/accounts/${accountId}/storage/kv/namespaces/${ns}/values/${encodeURIComponent(key)}`;
  const res = await fetch(url, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`KV GET ${key} → ${res.status}`);
  return await res.text();
}

const pending = JSON.parse((await kvGet(pendingKey)) || "[]");
if (!pending.includes(id)) pending.push(id);

await kvPut(metaKey, JSON.stringify(meta));
await kvPut(rawKey, Buffer.from(eml, "utf8").toString("base64"));
await kvPut(pendingKey, JSON.stringify(pending));

const inboxDir = join(labRoot, "data", "inbox");
await mkdir(inboxDir, { recursive: true });
const emlPath = join(inboxDir, `e2e-delay-${runId}.eml`);
await writeFile(emlPath, eml, "utf8");

console.log(
  JSON.stringify(
    {
      ok: true,
      runId,
      orderNumber,
      id,
      subject,
      to,
      from,
      emlPath,
      kv: { metaKey, rawKey, pending: pending.length },
    },
    null,
    2,
  ),
);
