#!/usr/bin/env node
/**
 * Gera .eml sintéticos (refund/payment) em data/inbox para eval de templates.
 * Uso: node mcp/test/e2e/write-template-complaints.mjs
 */
import { writeFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const inbox = join(
  dirname(fileURLToPath(import.meta.url)),
  "../../../data/inbox",
);

function mk(tag, subject, body, run) {
  const now = new Date();
  const mid = `<tpl-${run}-${Date.now()}@mail.gmail.com>`;
  const text = `${body}

Cliente: pedroaugusto.gti@gmail.com
E2E_RUN=${run}
[${tag}]
`;
  return [
    "Received: from mail-wm1-x335.google.com (2a00:1450:4864:20::335)",
    `        by cloudflare-email.com (cloudflare) id LabTpl${Date.now().toString(36)}`,
    `        for <suporte@guardiaofamilia.com.br>; ${now.toUTCString()}`,
    "Authentication-Results: mx.cloudflare.net; dkim=pass header.d=gmail.com",
    "MIME-Version: 1.0",
    "From: Pedro Augusto Oliveira <pedroaugusto.gti@gmail.com>",
    `Date: ${now.toUTCString()}`,
    `Message-ID: ${mid}`,
    `Subject: ${subject}`,
    "To: suporte@guardiaofamilia.com.br",
    'Content-Type: text/plain; charset="UTF-8"',
    "Content-Transfer-Encoding: 8bit",
    "",
    text,
  ].join("\r\n");
}

const refund = mk(
  "E2E-REFUND",
  "[E2E-REFUND] Reembolso pedido 10001",
  "Ola suporte,\n\nQuero reembolso do pedido 10001 (Stainless Steel Thermos Yellow, R$54,90). Solicito cancelamento com reembolso.",
  "tpl-refund-20261214",
);
const payment = mk(
  "E2E-PAYMENT",
  "[E2E-PAYMENT] Status pagamento pedido 10001",
  "Ola suporte,\n\nMeu pedido 10001 esta com pagamento cod_pending. Quero confirmar o status do pagamento na entrega (COD).\n\nNao peco reembolso.",
  "tpl-payment-20261214",
);

await writeFile(join(inbox, "tpl-refund-20261214.eml"), refund);
await writeFile(join(inbox, "tpl-payment-20261214.eml"), payment);
console.log("wrote tpl-refund-20261214.eml tpl-payment-20261214.eml");
