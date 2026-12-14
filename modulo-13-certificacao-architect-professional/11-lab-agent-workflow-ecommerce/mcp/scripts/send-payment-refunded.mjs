#!/usr/bin/env node
/**
 * Envia payment-refunded a partir de order_id / order_number EverShop.
 * Uso: node mcp/scripts/send-payment-refunded.mjs <orderRef> [amount] [isFullRefund] [transactionId]
 */
import { loadMcpConfig } from "../src/config/load-config.mjs";
import { initEvershopPool, closeEvershopPool } from "../src/db/pool.mjs";
import { sendPaymentRefunded } from "../src/domain/payment-refund.mjs";

const orderRef = process.argv[2];
const amountArg = process.argv[3];
const isFullArg = process.argv[4];
const transactionId = process.argv[5];

if (!orderRef) {
  console.error(
    "usage: send-payment-refunded.mjs <order_id|order_number> [amount] [isFullRefund] [transactionId]",
  );
  process.exit(1);
}

const config = await loadMcpConfig();
if (process.env.EMAIL_SEND_PROVIDER) {
  config.emailSend.provider = String(process.env.EMAIL_SEND_PROVIDER);
}

initEvershopPool(config);

try {
  /** @type {boolean|undefined} */
  let is_full_refund;
  if (isFullArg === "1" || isFullArg === "true") is_full_refund = true;
  else if (isFullArg === "0" || isFullArg === "false") is_full_refund = false;

  const result = await sendPaymentRefunded({
    orderRef,
    amount:
      amountArg != null && amountArg !== "" ? Number(amountArg) : undefined,
    is_full_refund,
    transaction_id: transactionId || undefined,
    emailSend: config.emailSend,
    inboxPostgres: config.inboxPostgres,
    support_email: config.emailSend.from,
  });

  if (result?.error) {
    console.error(JSON.stringify(result, null, 2));
    process.exit(1);
  }

  console.log(
    JSON.stringify(
      {
        ok: true,
        order_ref: orderRef,
        to: result.to,
        subject: result.subject,
        template: result.template,
        status: result.status,
        provider: result.provider,
        replayed: result.replayed || false,
      },
      null,
      2,
    ),
  );
} finally {
  await closeEvershopPool();
}
