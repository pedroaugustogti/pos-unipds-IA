#!/usr/bin/env node
/**
 * Reenvia outbound: purchase + payment + shipment para um pedido.
 * Uso: node mcp/scripts/resend-order-outbound.mjs <order_number> [toEmail]
 */
import { loadMcpConfig } from "../src/config/load-config.mjs";
import { initEvershopPool, closeEvershopPool, getEvershopPool } from "../src/db/pool.mjs";
import { findOrder } from "../src/domain/orders.mjs";
import { sendOrderPurchaseConfirmation } from "../src/domain/purchase-confirmation.mjs";
import { sendPaymentIdentified } from "../src/domain/payment-identification.mjs";
import { sendShipmentNotification } from "../src/domain/shipment-notification.mjs";

const orderRef = process.argv[2];
const toOverride = process.argv[3];
if (!orderRef) {
  console.error(
    "usage: resend-order-outbound.mjs <order_number> [toEmail]",
  );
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
  const to = toOverride || order.customer_email;
  const stamp = Date.now();

  const purchase = await sendOrderPurchaseConfirmation({
    order,
    to,
    emailSend: config.emailSend,
    inboxPostgres: config.inboxPostgres,
    support_email: config.emailSend.from,
    idempotency_key: `resend-purchase-${order.order_number}-${stamp}`,
  });

  const payment = await sendPaymentIdentified({
    orderRef: order.order_number,
    to,
    payment_status: order.payment_status,
    emailSend: config.emailSend,
    inboxPostgres: config.inboxPostgres,
    support_email: config.emailSend.from,
    idempotency_key: `resend-payment-${order.order_number}-${stamp}`,
  });

  const pool = getEvershopPool();
  const shipRes = await pool.query(
    `SELECT shipment_id FROM shipment
     WHERE shipment_order_id = $1
     ORDER BY shipment_id DESC LIMIT 1`,
    [Number(order.id)],
  );
  const shipmentId = shipRes.rows[0]?.shipment_id;
  let shipment = { error: "sem shipment" };
  if (shipmentId) {
    shipment = await sendShipmentNotification({
      shipmentId,
      template: "shipment-shipped",
      to,
      emailSend: config.emailSend,
      inboxPostgres: config.inboxPostgres,
      support_email: config.emailSend.from,
      idempotency_key: `resend-shipped-${order.order_number}-${stamp}`,
    });
  }

  console.log(
    JSON.stringify(
      {
        ok: !(purchase?.error || payment?.error || shipment?.error),
        to,
        order_number: order.order_number,
        purchase: purchase?.error || {
          status: purchase.status,
          provider: purchase.provider,
          subject: purchase.subject,
        },
        payment: payment?.error || {
          status: payment.status,
          provider: payment.provider,
          subject: payment.subject,
        },
        shipment: shipment?.error || {
          shipment_id: shipmentId,
          status: shipment.status,
          provider: shipment.provider,
          subject: shipment.subject,
        },
      },
      null,
      2,
    ),
  );

  if (purchase?.error || payment?.error || shipment?.error) process.exit(1);
} finally {
  await closeEvershopPool();
}
