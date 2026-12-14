/**
 * Casos de suporte: atraso na entrega + produto errado/defeito.
 * Persistência: order_activity + order.meta_data (idempotente).
 */
import { getEvershopPool } from "../db/pool.mjs";
import { assertOrderClaimant } from "../lib/order-ownership.mjs";
import { toCents } from "./money.mjs";

const PRODUCT_ISSUE_TYPES = new Set([
  "wrong_item",
  "defect",
  "damaged",
  "missing_item",
]);

const RESOLUTIONS = new Set(["replacement", "refund", "store_credit"]);

/**
 * @param {string} orderRef
 * @param {import('pg').Pool | import('pg').PoolClient} client
 */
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

async function loadShipments(client, orderId) {
  const { rows } = await client.query(
    `SELECT shipment_id, uuid, carrier, tracking_number, tracking_url,
            status, shipped_at, delivered_at, canceled_at, created_at
     FROM shipment
     WHERE shipment_order_id = $1
     ORDER BY shipment_id`,
    [orderId],
  );
  return rows.map((r) => ({
    id: String(r.shipment_id),
    uuid: r.uuid,
    carrier: r.carrier,
    tracking_number: r.tracking_number,
    tracking_url: r.tracking_url,
    status: r.status,
    shipped_at: r.shipped_at,
    delivered_at: r.delivered_at,
    canceled_at: r.canceled_at,
    created_at: r.created_at,
  }));
}

async function insertActivity(client, orderId, comment) {
  const { rows } = await client.query(
    `INSERT INTO order_activity (order_activity_order_id, comment, customer_notified)
     VALUES ($1, $2, false)
     RETURNING order_activity_id, uuid, created_at`,
    [orderId, comment],
  );
  return rows[0];
}

function daysBetween(from, to = new Date()) {
  if (!from) return null;
  const a = new Date(from).getTime();
  if (!Number.isFinite(a)) return null;
  return Math.max(0, Math.floor((to.getTime() - a) / 86_400_000));
}

function readMeta(row) {
  const m = row.meta_data;
  if (!m) return {};
  if (typeof m === "string") {
    try {
      return JSON.parse(m) || {};
    } catch {
      return {};
    }
  }
  return typeof m === "object" ? { ...m } : {};
}

/**
 * Atraso na entrega: avalia shipment + SLA, registra caso idempotente.
 * @param {{
 *   order_id: string,
 *   claimant_email: string,
 *   claimed_delay_days?: number,
 *   customer_note?: string,
 *   idempotency_key: string,
 *   deliverySlaDays: number,
 * }} args
 */
export async function reportDeliveryDelay(args) {
  const {
    order_id,
    claimant_email,
    claimed_delay_days,
    customer_note,
    idempotency_key,
    deliverySlaDays,
  } = args;
  const pool = getEvershopPool();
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

    const meta = readMeta(row);
    const cases = { ...(meta.lab_delivery_cases || {}) };
    if (cases[idempotency_key]) {
      await client.query("COMMIT");
      return { ...cases[idempotency_key], replayed: true };
    }

    const shipments = await loadShipments(client, row.order_id);
    const shipmentStatus = String(row.shipment_status || "pending").toLowerCase();
    const daysSincePlaced = daysBetween(row.placed_at || row.created_at);
    const daysSinceShip = daysBetween(shipments[0]?.shipped_at);
    const overdue =
      shipmentStatus === "pending" || shipmentStatus === "shipped"
        ? (daysSincePlaced ?? 0) > deliverySlaDays
        : false;

    let assessment;
    let recommended_actions;
    if (shipmentStatus === "delivered") {
      assessment = "already_delivered";
      recommended_actions = [
        "Informar que o pedido consta como entregue",
        "Se item errado/defeito → report_product_issue",
      ];
    } else if (shipmentStatus === "canceled" || shipmentStatus === "cancelled") {
      assessment = "shipment_canceled";
      recommended_actions = [
        "Confirmar cancelamento com o cliente",
        "Se houver cobrança → verify_payment / process_refund",
      ];
    } else if (shipmentStatus === "shipped") {
      assessment = overdue ? "in_transit_overdue" : "in_transit";
      recommended_actions = [
        "Compartilhar tracking com o cliente",
        "Acionar transportadora se overdue",
        overdue ? "Oferecer credit/refund se SLA estourado" : "Aguardar prazo SLA",
      ];
    } else {
      assessment = overdue ? "fulfillment_delayed" : "awaiting_fulfillment";
      recommended_actions = overdue
        ? [
            "Escalar fulfillment",
            "Oferecer cancelamento + process_refund se elegível",
          ]
        : ["Informar prazo estimado dentro do SLA", "Monitorar até ship"];
    }

    const casePayload = {
      case_id: idempotency_key,
      type: "delivery_delay",
      order_id: row.order_number,
      order_uuid: row.uuid,
      shipment_status: shipmentStatus,
      payment_status: row.payment_status,
      days_since_placed: daysSincePlaced,
      days_since_shipped: daysSinceShip,
      delivery_sla_days: deliverySlaDays,
      overdue,
      claimed_delay_days: claimed_delay_days ?? null,
      customer_note: customer_note || null,
      assessment,
      recommended_actions,
      shipments,
      created_at: new Date().toISOString(),
      replayed: false,
    };

    const activity = await insertActivity(
      client,
      row.order_id,
      [
        `[lab-mcp] delivery_delay case=${idempotency_key}`,
        `assessment=${assessment} overdue=${overdue}`,
        `sla_days=${deliverySlaDays} days_since_placed=${daysSincePlaced}`,
        customer_note ? `note=${customer_note}` : null,
      ]
        .filter(Boolean)
        .join(" | "),
    );
    casePayload.activity_id = activity.uuid;

    cases[idempotency_key] = casePayload;
    await client.query(
      `UPDATE public."order"
       SET meta_data = COALESCE(meta_data, '{}'::jsonb) || $2::jsonb,
           updated_at = CURRENT_TIMESTAMP
       WHERE order_id = $1`,
      [
        row.order_id,
        JSON.stringify({
          lab_delivery_cases: cases,
          lab_last_delivery_case: idempotency_key,
        }),
      ],
    );

    await client.query("COMMIT");
    return casePayload;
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

/**
 * Produto errado / defeito / danificado / faltante.
 * @param {{
 *   order_id: string,
 *   claimant_email: string,
 *   issue_type: string,
 *   sku?: string,
 *   qty?: number,
 *   description?: string,
 *   preferred_resolution?: string,
 *   idempotency_key: string,
 * }} args
 */
export async function reportProductIssue(args) {
  const {
    order_id,
    claimant_email,
    issue_type,
    sku,
    qty,
    description,
    preferred_resolution,
    idempotency_key,
  } = args;

  const type = String(issue_type || "").toLowerCase();
  if (!PRODUCT_ISSUE_TYPES.has(type)) {
    return {
      error: `issue_type inválido: ${issue_type}. Use: wrong_item|defect|damaged|missing_item`,
    };
  }
  const resolution = preferred_resolution
    ? String(preferred_resolution).toLowerCase()
    : null;
  if (resolution && !RESOLUTIONS.has(resolution)) {
    return {
      error: `preferred_resolution inválido. Use: replacement|refund|store_credit`,
    };
  }

  const pool = getEvershopPool();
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

    const meta = readMeta(row);
    const cases = { ...(meta.lab_product_issues || {}) };
    if (cases[idempotency_key]) {
      await client.query("COMMIT");
      return { ...cases[idempotency_key], replayed: true };
    }

    const items = await loadOrderItems(client, row.order_id);
    let matchedItem = null;
    if (sku) {
      matchedItem = items.find(
        (i) => String(i.sku).toLowerCase() === String(sku).toLowerCase(),
      );
      if (!matchedItem) {
        await client.query("ROLLBACK");
        return {
          error: `SKU ${sku} não pertence ao pedido ${row.order_number}`,
        };
      }
      if (qty != null && qty > matchedItem.qty) {
        await client.query("ROLLBACK");
        return {
          error: `qty=${qty} maior que item no pedido (${matchedItem.qty})`,
        };
      }
    }

    const shipmentStatus = String(row.shipment_status || "pending").toLowerCase();
    const eligibleShipment = ["shipped", "delivered"].includes(shipmentStatus);
    const assessment = eligibleShipment
      ? "eligible"
      : shipmentStatus === "canceled" || shipmentStatus === "cancelled"
        ? "shipment_canceled"
        : "premature_claim";

    const suggested_resolution =
      resolution ||
      (type === "wrong_item" || type === "missing_item"
        ? "replacement"
        : "refund");

    const recommended_actions = [];
    if (assessment === "premature_claim") {
      recommended_actions.push(
        "Pedido ainda não enviado/entregue — validar com cliente",
        "Se for atraso → report_delivery_delay",
      );
    } else if (assessment === "shipment_canceled") {
      recommended_actions.push(
        "Shipment cancelado — verificar pagamento e reembolso",
      );
    } else if (suggested_resolution === "refund") {
      recommended_actions.push(
        `process_refund com reason_id=${type === "defect" ? "defect" : type}`,
      );
    } else if (suggested_resolution === "replacement") {
      recommended_actions.push(
        "Abrir reenvio/RMA no fulfillment",
        "Opcional: process_refund se cliente recusar troca",
      );
    } else {
      recommended_actions.push("Registrar crédito em loja (manual/admin)");
    }

    const casePayload = {
      case_id: idempotency_key,
      type: "product_issue",
      issue_type: type,
      order_id: row.order_number,
      order_uuid: row.uuid,
      shipment_status: shipmentStatus,
      payment_status: row.payment_status,
      sku: matchedItem?.sku || sku || null,
      qty: qty ?? matchedItem?.qty ?? null,
      item: matchedItem || null,
      description: description || null,
      preferred_resolution: resolution,
      suggested_resolution,
      assessment,
      eligible: assessment === "eligible",
      recommended_actions,
      created_at: new Date().toISOString(),
      replayed: false,
    };

    const activity = await insertActivity(
      client,
      row.order_id,
      [
        `[lab-mcp] product_issue case=${idempotency_key}`,
        `issue_type=${type}`,
        sku ? `sku=${sku}` : null,
        qty != null ? `qty=${qty}` : null,
        `resolution=${suggested_resolution}`,
        description ? `desc=${description}` : null,
      ]
        .filter(Boolean)
        .join(" | "),
    );
    casePayload.activity_id = activity.uuid;

    cases[idempotency_key] = casePayload;
    await client.query(
      `UPDATE public."order"
       SET meta_data = COALESCE(meta_data, '{}'::jsonb) || $2::jsonb,
           updated_at = CURRENT_TIMESTAMP
       WHERE order_id = $1`,
      [
        row.order_id,
        JSON.stringify({
          lab_product_issues: cases,
          lab_last_product_issue: idempotency_key,
        }),
      ],
    );

    await client.query("COMMIT");
    return casePayload;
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

