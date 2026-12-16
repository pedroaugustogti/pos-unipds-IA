/**
 * Lookups + refund idempotente no schema EverShop.
 */
import { getEvershopPool } from "../db/pool.mjs";
import { assertOrderClaimant } from "../lib/order-ownership.mjs";
import { toCents, fromCents } from "./money.mjs";
import {
  evaluateRefundDecision,
  loadRefundPolicy,
  markApprovalConsumed,
  readApproval,
} from "./refund-policy.mjs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const REPO_ROOT = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");

const REFUNDABLE_PAYMENT = new Set([
  "paid",
  "cod_pending",
  "processing",
  "partially_refunded",
]);

/**
 * Map EverShop payment_status → status de lab (verify_payment / process_refund).
 * @param {string | null} paymentStatus
 * @param {Array<{ payment_action?: string }>} transactions
 */
function mapPaymentStatus(paymentStatus, transactions = []) {
  const raw = String(paymentStatus || "").toLowerCase();
  if (raw === "refunded") return "refunded";
  if (raw === "partially_refunded") return "partially_refunded";
  if (raw === "failed" || raw === "canceled" || raw === "cancelled") {
    return "failed";
  }
  if (raw === "paid") return "captured";
  if (raw === "cod_pending") {
    const hasAuth = transactions.some(
      (t) => String(t.payment_action || "").toLowerCase() === "authorize",
    );
    return hasAuth ? "captured" : "pending";
  }
  if (raw === "processing" || raw === "pending") return "pending";
  const hasCapture = transactions.some((t) =>
    ["capture", "authorize"].includes(
      String(t.payment_action || "").toLowerCase(),
    ),
  );
  if (hasCapture) return "captured";
  return raw || "unknown";
}

function customerDto(row) {
  return {
    id: String(row.customer_id),
    uuid: row.uuid,
    email: row.email,
    full_name: row.full_name,
    name: row.full_name,
    status: Number(row.status) === 1 ? "active" : "inactive",
    group_id: row.group_id,
    created_at: row.created_at,
  };
}

async function loadOrderItems(client, orderId) {
  const { rows } = await client.query(
    `SELECT product_sku, product_name, qty, product_price, final_price,
            line_total, line_total_incl_tax, variant_options
     FROM order_item
     WHERE order_item_order_id = $1
     ORDER BY order_item_id`,
    [orderId],
  );
  return rows.map((r) => ({
    sku: r.product_sku,
    name: r.product_name,
    qty: Number(r.qty),
    unit_cents: toCents(r.final_price ?? r.product_price),
    line_total_cents: toCents(r.line_total_incl_tax ?? r.line_total),
    variant_options: r.variant_options || null,
  }));
}

async function loadTransactions(client, orderId) {
  const { rows } = await client.query(
    `SELECT payment_transaction_id, uuid, transaction_id, transaction_type,
            amount, payment_action, parent_transaction_id, additional_information,
            created_at
     FROM payment_transaction
     WHERE payment_transaction_order_id = $1
     ORDER BY payment_transaction_id`,
    [orderId],
  );
  return rows;
}

function orderDto(row, items, transactions, shipping = null) {
  const grand = Number(row.grand_total);
  const shippingRecipient = shipping?.recipient
    ? String(shipping.recipient).trim()
    : null;
  const shippingGiven = shipping?.given_name
    ? String(shipping.given_name).trim()
    : null;
  const shippingFamily = shipping?.family_name
    ? String(shipping.family_name).trim()
    : null;
  return {
    id: String(row.order_id),
    order_id: String(row.order_number),
    order_number: row.order_number,
    uuid: row.uuid,
    customer_id: row.customer_id != null ? String(row.customer_id) : null,
    customer_email: row.customer_email,
    customer_full_name: row.customer_full_name,
    shipping_recipient: shippingRecipient,
    shipping_given_name: shippingGiven,
    shipping_family_name: shippingFamily,
    status: row.status,
    payment_status: row.payment_status,
    shipment_status: row.shipment_status,
    currency: row.currency,
    grand_total: grand,
    total_cents: toCents(grand),
    payment_method: row.payment_method,
    payment_method_name: row.payment_method_name,
    items,
    transactions: transactions.map((t) => ({
      id: t.uuid,
      transaction_id: t.transaction_id,
      type: t.transaction_type,
      action: t.payment_action,
      amount_cents: toCents(t.amount),
      created_at: t.created_at,
    })),
    created_at: row.created_at,
    placed_at: row.placed_at,
  };
}

async function loadShippingAddress(client, shippingAddressId) {
  if (shippingAddressId == null) return null;
  const { rows } = await client.query(
    `SELECT recipient, given_name, family_name
     FROM order_address
     WHERE order_address_id = $1
     LIMIT 1`,
    [shippingAddressId],
  );
  return rows[0] || null;
}

/**
 * Resolve pedido por order_number, uuid ou order_id numérico.
 * Aceita "10001", "ORD-10001", UUID.
 */
export async function findOrder(orderRef) {
  const pool = getEvershopPool();
  const raw = String(orderRef || "").trim();
  if (!raw) return null;

  const numberCandidates = [raw];
  const m = raw.match(/^(?:ORD-)?(\d+)$/i);
  if (m) numberCandidates.push(m[1]);

  const { rows } = await pool.query(
    `SELECT *
     FROM public."order"
     WHERE order_number = ANY($1::text[])
        OR uuid::text = $2
        OR ($3::boolean AND order_id = $4::int)
     LIMIT 1`,
    [
      numberCandidates,
      raw,
      /^\d+$/.test(raw),
      /^\d+$/.test(raw) ? Number(raw) : 0,
    ],
  );
  if (!rows[0]) return null;

  const items = await loadOrderItems(pool, rows[0].order_id);
  const transactions = await loadTransactions(pool, rows[0].order_id);
  const shipping = await loadShippingAddress(
    pool,
    rows[0].shipping_address_id,
  );
  return orderDto(rows[0], items, transactions, shipping);
}

export async function findCustomer({ customer_id, email }) {
  const pool = getEvershopPool();
  let row;
  if (customer_id) {
    const id = String(customer_id).trim();
    const { rows } = await pool.query(
      `SELECT customer_id, uuid, email, full_name, status, group_id, created_at
       FROM customer
       WHERE uuid::text = $1
          OR ($2::boolean AND customer_id = $3::int)
       LIMIT 1`,
      [id, /^\d+$/.test(id), /^\d+$/.test(id) ? Number(id) : 0],
    );
    row = rows[0];
  } else if (email) {
    const { rows } = await pool.query(
      `SELECT customer_id, uuid, email, full_name, status, group_id, created_at
       FROM customer
       WHERE lower(email) = lower($1)
       LIMIT 1`,
      [String(email).trim()],
    );
    row = rows[0];
  } else {
    throw new Error("Informe customer_id ou email");
  }
  return row ? customerDto(row) : null;
}

/**
 * @param {string} orderRef
 * @param {{ claimant_email?: string }} [opts] Se claimant_email informado, aplica ownership gate
 */
export async function verifyPayment(orderRef, opts = {}) {
  const order = await findOrder(orderRef);
  if (!order) return null;

  if (Object.prototype.hasOwnProperty.call(opts, "claimant_email")) {
    const ownership = assertOrderClaimant(order, opts.claimant_email);
    if (!ownership.ok) {
      return { error: ownership.error, code: ownership.code };
    }
  }

  const pool = getEvershopPool();
  const txs = await loadTransactions(pool, Number(order.id));
  const status = mapPaymentStatus(order.payment_status, txs);
  const primary =
    txs.find((t) =>
      ["capture", "authorize"].includes(
        String(t.payment_action || "").toLowerCase(),
      ),
    ) || txs[0];

  return {
    id: primary?.uuid || order.uuid,
    order_id: order.order_number,
    order_uuid: order.uuid,
    status,
    amount_cents: order.total_cents,
    currency: order.currency,
    method: order.payment_method,
    method_name: order.payment_method_name,
    payment_status_raw: order.payment_status,
    transaction_id: primary?.transaction_id || null,
    transactions: order.transactions,
  };
}

async function loadOrderRow(client, orderRef) {
  const raw = String(orderRef || "").trim();
  if (!raw) return null;
  const numberCandidates = [raw];
  const m = raw.match(/^(?:ORD-)?(\d+)$/i);
  if (m) numberCandidates.push(m[1]);
  const { rows } = await client.query(
    `SELECT *
     FROM public."order"
     WHERE order_number = ANY($1::text[])
        OR uuid::text = $2
        OR ($3::boolean AND order_id = $4::int)
     LIMIT 1
     FOR UPDATE`,
    [
      numberCandidates,
      raw,
      /^\d+$/.test(raw),
      /^\d+$/.test(raw) ? Number(raw) : 0,
    ],
  );
  return rows[0] || null;
}

/**
 * Refund idempotente: payment_transaction.payment_action=refund + update order.
 * @param {{
 *   order_id: string,
 *   amount_cents: number,
 *   currency: string,
 *   reason_id: string,
 *   idempotency_key: string,
 *   claimant_email: string,
 * }} args
 */
export async function processRefund({
  order_id,
  amount_cents,
  currency,
  reason_id,
  idempotency_key,
  claimant_email,
}, deps = {}) {
  const pool = deps.pool ?? getEvershopPool();
  const client = await pool.connect();
  try {
    await client.query("BEGIN");

    const row = await loadOrderRow(client, order_id);
    if (!row) {
      await client.query("ROLLBACK");
      return { error: `Pedido ${order_id} não encontrado` };
    }

    const ownership = assertOrderClaimant(row, claimant_email);
    if (!ownership.ok) {
      await client.query("ROLLBACK");
      return { error: ownership.error, code: ownership.code };
    }

    const orderCurrency = String(row.currency || "").toUpperCase();
    if (orderCurrency !== String(currency).toUpperCase()) {
      await client.query("ROLLBACK");
      return {
        error: `Currency mismatch: order=${row.currency} arg=${currency}`,
      };
    }

    const totalCents = toCents(row.grand_total);
    if (amount_cents > totalCents) {
      await client.query("ROLLBACK");
      return { error: "amount_cents maior que total do pedido" };
    }

    const txs = await loadTransactions(client, row.order_id);
    const key = idempotency_key;
    const existing = txs.find((t) => t.transaction_id === key);
    if (existing) {
      await client.query("COMMIT");
      return {
        refund_id: existing.uuid,
        order_id: row.order_number,
        order_uuid: row.uuid,
        payment_id: existing.uuid,
        amount_cents: toCents(existing.amount),
        currency: row.currency,
        reason_id,
        status: "succeeded",
        payment_status: row.payment_status,
        created_at: existing.created_at,
        replayed: true,
        idempotency_key: key,
      };
    }

    const mapped = mapPaymentStatus(row.payment_status, txs);
    if (
      !REFUNDABLE_PAYMENT.has(String(row.payment_status || "").toLowerCase()) &&
      mapped !== "captured" &&
      mapped !== "partially_refunded"
    ) {
      await client.query("ROLLBACK");
      return {
        error: `Refund bloqueado: payment_status=${row.payment_status} (mapped=${mapped})`,
      };
    }

    // Limite cumulativo: nunca reembolsar mais que o saldo do pedido.
    const refundedBefore = txs
      .filter((t) => String(t.payment_action || "").toLowerCase() === "refund")
      .reduce((sum, t) => sum + toCents(t.amount), 0);
    if (refundedBefore + amount_cents > totalCents) {
      await client.query("ROLLBACK");
      return {
        error: `saldo reembolsável excedido: total=${totalCents} já_reembolsado=${refundedBefore} solicitado=${amount_cents}`,
        code: "over_refund",
      };
    }

    // HITL: decisão única (refund-policy.mjs). A exposição inclui reembolsos anteriores.
    const decision = evaluateRefundDecision({
      policy: loadRefundPolicy(REPO_ROOT),
      args: {
        order_id: row.order_number,
        amount_cents,
        reason_id,
        currency: orderCurrency,
      },
      refunded_before_cents: refundedBefore,
      approval: readApproval(REPO_ROOT, row.order_number),
    });
    if (!decision.canExecute) {
      await client.query("ROLLBACK");
      return {
        error: `hitl_required: ${decision.reason}`,
        code: "hitl_required",
      };
    }

    const amountDec = fromCents(amount_cents);
    const info = JSON.stringify({
      source: "lab-mcp-process_refund",
      reason_id,
      amount_cents,
    });

    const insert = await client.query(
      `INSERT INTO payment_transaction (
         payment_transaction_order_id, transaction_id, transaction_type,
         amount, payment_action, additional_information
       ) VALUES ($1, $2, $3, $4::numeric, $5, $6)
       RETURNING payment_transaction_id, uuid, amount, created_at`,
      [row.order_id, key, "offline", amountDec, "refund", info],
    );
    const refundTx = insert.rows[0];

    const refundedCents =
      txs
        .filter((t) => String(t.payment_action || "").toLowerCase() === "refund")
        .reduce((s, t) => s + toCents(t.amount), 0) + amount_cents;
    const nextStatus =
      refundedCents >= totalCents ? "refunded" : "partially_refunded";

    await client.query(
      `UPDATE public."order"
       SET payment_status = $2,
           meta_data = COALESCE(meta_data, '{}'::jsonb) || $3::jsonb,
           updated_at = CURRENT_TIMESTAMP
       WHERE order_id = $1`,
      [
        row.order_id,
        nextStatus,
        JSON.stringify({
          lab_last_refund_key: key,
          lab_last_refund_reason: reason_id,
        }),
      ],
    );

    await client.query("COMMIT");
    if (decision.decision === "hitl") {
      // Uso único: só marca depois do COMMIT, para não consumir aprovação de transação revertida.
      markApprovalConsumed(REPO_ROOT, row.order_number, refundTx.uuid);
    }
    return {
      refund_id: refundTx.uuid,
      order_id: row.order_number,
      order_uuid: row.uuid,
      payment_id: refundTx.uuid,
      amount_cents,
      currency: row.currency,
      reason_id,
      status: "succeeded",
      payment_status: nextStatus,
      created_at: refundTx.created_at,
      replayed: false,
      decision: decision.decision,
      exposure_cents: decision.exposure_cents,
      idempotency_key: key,
    };
  } catch (e) {
    try {
      await client.query("ROLLBACK");
    } catch {
      /* ignore */
    }
    throw e;
  } finally {
    client.release();
  }
}
