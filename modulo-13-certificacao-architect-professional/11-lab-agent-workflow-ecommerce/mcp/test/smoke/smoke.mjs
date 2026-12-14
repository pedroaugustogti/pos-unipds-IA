#!/usr/bin/env node
/**
 * Smoke: lookups + support cases.
 * Fixtures: config/mcp.json → smoke
 * Conexão: config/infra.json → postgresEvershop
 */
import { loadMcpConfig } from "../../src/config/load-config.mjs";
import { initEvershopPool, closeEvershopPool } from "../../src/db/pool.mjs";
import {
  findCustomer,
  findOrder,
  verifyPayment,
} from "../../src/domain/orders.mjs";
import {
  reportDeliveryDelay,
  reportProductIssue,
} from "../../src/domain/support-cases.mjs";

const config = await loadMcpConfig();
if (!config.smoke?.email || !config.smoke?.orderId) {
  throw new Error(
    "config/mcp.json: smoke.email e smoke.orderId obrigatórios para mcp:smoke",
  );
}

initEvershopPool(config);

const orderId = config.smoke.orderId;

try {
  const customer = await findCustomer({ email: config.smoke.email });
  console.log("lookup_customer", JSON.stringify(customer, null, 2));

  const order = await findOrder(orderId);
  console.log("lookup_order", JSON.stringify(order, null, 2));

  const payment = await verifyPayment(orderId);
  console.log("verify_payment", JSON.stringify(payment, null, 2));

  const delay = await reportDeliveryDelay({
    order_id: orderId,
    claimed_delay_days: 5,
    customer_note: "smoke delivery delay",
    idempotency_key: `smoke-delivery-${orderId}`,
    deliverySlaDays: config.support.deliverySlaDays,
  });
  console.log("report_delivery_delay", JSON.stringify(delay, null, 2));

  const sku = order?.items?.[0]?.sku;
  const product = await reportProductIssue({
    order_id: orderId,
    issue_type: "defect",
    sku,
    qty: 1,
    description: "smoke product defect",
    preferred_resolution: "refund",
    idempotency_key: `smoke-product-${orderId}`,
  });
  console.log("report_product_issue", JSON.stringify(product, null, 2));
} finally {
  await closeEvershopPool();
}
