#!/usr/bin/env node
/**
 * Envia payment-identified a partir de order_id / order_number EverShop.
 * Uso: node mcp/scripts/send-payment-identified.mjs <orderRef> [paymentStatus]
 */
import { loadMcpConfig } from "../src/config/load-config.mjs";
import { initEvershopPool, closeEvershopPool } from "../src/db/pool.mjs";
import { sendPaymentIdentified } from "../src/domain/payment-identification.mjs";

const orderRef = process.argv[2];
const paymentStatus = process.argv[3];
if (!orderRef) {
  console.error(
    "usage: send-payment-identified.mjs <order_id|order_number> [paymentStatus]",
  );
  process.exit(1);
}

const config = await loadMcpConfig();
if (process.env.EMAIL_SEND_PROVIDER) {
  config.emailSend.provider = String(process.env.EMAIL_SEND_PROVIDER);
}

initEvershopPool(config);

try {
  const result = await sendPaymentIdentified({
    orderRef,
    payment_status: paymentStatus,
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
