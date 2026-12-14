#!/usr/bin/env node
/**
 * Smoke: lookups + support cases.
 * Fixtures: config/test/smoke.json
 * Conexão: config/infra.json → postgresEvershop
 */
import {
  loadMcpConfig,
  loadSmokeConfig,
} from "../../src/config/load-config.mjs";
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
const smoke = await loadSmokeConfig(config.root);

initEvershopPool(config);

const orderId = smoke.orderId;

try {
  const customer = await findCustomer({ email: smoke.email });
  console.log("lookup_customer", JSON.stringify(customer, null, 2));

  const order = await findOrder(orderId);
  console.log("lookup_order", JSON.stringify(order, null, 2));

  const payment = await verifyPayment(orderId);
  console.log("verify_payment", JSON.stringify(payment, null, 2));

  const claimant = order?.customer_email || smoke.email;
  const delay = await reportDeliveryDelay({
    order_id: orderId,
    claimant_email: claimant,
    claimed_delay_days: 5,
    customer_note: "smoke delivery delay",
    idempotency_key: `smoke-delivery-${orderId}`,
    deliverySlaDays: config.support.deliverySlaDays,
  });
  console.log("report_delivery_delay", JSON.stringify(delay, null, 2));

  const sku = order?.items?.[0]?.sku;
  const product = await reportProductIssue({
    order_id: orderId,
    claimant_email: claimant,
    issue_type: "defect",
    sku,
    qty: 1,
    description: "smoke product defect",
    preferred_resolution: "refund",
    idempotency_key: `smoke-product-${orderId}`,
  });
  console.log("report_product_issue", JSON.stringify(product, null, 2));

  const mismatch = await reportProductIssue({
    order_id: orderId,
    claimant_email: "outro.cliente@example.com",
    issue_type: "damaged",
    sku,
    qty: 1,
    description: "smoke ownership mismatch",
    preferred_resolution: "refund",
    idempotency_key: `smoke-ownership-mismatch-${orderId}`,
  });
  console.log("ownership_mismatch", JSON.stringify(mismatch, null, 2));
  if (mismatch?.code !== "ownership_mismatch" && !/ownership_mismatch/.test(mismatch?.error || "")) {
    throw new Error("expected ownership_mismatch for foreign claimant_email");
  }
} finally {
  await closeEvershopPool();
}
