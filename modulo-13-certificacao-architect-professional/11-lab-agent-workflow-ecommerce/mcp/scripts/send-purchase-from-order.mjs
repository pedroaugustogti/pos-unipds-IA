#!/usr/bin/env node
/**
 * Envia purchase-confirmation a partir de um pedido EverShop.
 * Ops produção: outbound purchase-confirmation.
 * Uso: node mcp/scripts/send-purchase-from-order.mjs <order_number>
 * Env: EMAIL_SEND_PROVIDER=file para forçar outbox local.
 */
import { loadMcpConfig } from "../src/config/load-config.mjs";
import { initEvershopPool, closeEvershopPool } from "../src/db/pool.mjs";
import { findOrder } from "../src/domain/orders.mjs";
import { sendOrderPurchaseConfirmation } from "../src/domain/purchase-confirmation.mjs";

const orderRef = process.argv[2];
if (!orderRef) {
  console.error("usage: send-purchase-from-order.mjs <order_number>");
  process.exit(1);
}

const config = await loadMcpConfig();
if (process.env.EMAIL_SEND_PROVIDER) {
  config.emailSend.provider = String(process.env.EMAIL_SEND_PROVIDER);
}

initEvershopPool(config);

try {
  const order = await findOrder(orderRef);
  if (!order) {
    console.error(JSON.stringify({ error: `pedido não encontrado: ${orderRef}` }));
    process.exit(1);
  }

  const result = await sendOrderPurchaseConfirmation({
    order,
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
        order_number: order.order_number,
        to: result.to,
        subject: result.subject,
        template: result.template,
        status: result.status,
        provider: result.provider,
        replayed: result.replayed || false,
        outbox_path: result.path || null,
      },
      null,
      2,
    ),
  );
} finally {
  await closeEvershopPool();
}
