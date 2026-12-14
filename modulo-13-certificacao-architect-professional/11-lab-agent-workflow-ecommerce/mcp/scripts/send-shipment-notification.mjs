#!/usr/bin/env node
/**
 * Envia shipment-shipped | shipment-delivered | shipment-canceled.
 * Uso: node mcp/scripts/send-shipment-notification.mjs <shipmentId> <template>
 * Env: EMAIL_SEND_PROVIDER=file para forçar outbox local.
 */
import { loadMcpConfig } from "../src/config/load-config.mjs";
import { initEvershopPool, closeEvershopPool } from "../src/db/pool.mjs";
import { sendShipmentNotification } from "../src/domain/shipment-notification.mjs";

const shipmentId = process.argv[2];
const template = process.argv[3];
if (!shipmentId || !template) {
  console.error(
    "usage: send-shipment-notification.mjs <shipmentId> <shipment-shipped|shipment-delivered|shipment-canceled>",
  );
  process.exit(1);
}

const config = await loadMcpConfig();
if (process.env.EMAIL_SEND_PROVIDER) {
  config.emailSend.provider = String(process.env.EMAIL_SEND_PROVIDER);
}

initEvershopPool(config);

try {
  const result = await sendShipmentNotification({
    shipmentId,
    template,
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
        shipment_id: shipmentId,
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
