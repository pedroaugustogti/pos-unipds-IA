/**
 * Notificações outbound de envio/entrega (EverShop shipment_*).
 */
import { getEvershopPool } from "../db/pool.mjs";
import {
  formatBrl,
  labelShipmentStatus,
  labelTracking,
  resolveCustomerGreetingName,
} from "../lib/email-labels.mjs";
import { sendSupportEmail } from "./email-dispatch.mjs";
import { findOrder } from "./orders.mjs";

/**
 * @param {unknown} value
 */
function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

/**
 * @param {Array<{ qty?: number, name?: string, sku?: string }>} items
 */
function buildItemsHtml(items) {
  if (!Array.isArray(items) || !items.length) return "<div>—</div>";
  return items
    .map((it) => {
      const qty = Number(it.qty) || 1;
      const name = String(it.name || it.sku || "item");
      return `<div style="padding:4px 0;border-bottom:1px solid #e5e7eb;">${qty}× ${escapeHtml(name)}</div>`;
    })
    .join("");
}

/**
 * @param {number|string} shipmentId
 */
export async function loadShipmentBundle(shipmentId) {
  const pool = getEvershopPool();
  const id = Number(shipmentId);
  if (!Number.isFinite(id) || id <= 0) {
    return { error: `shipment_id inválido: ${shipmentId}` };
  }

  const shipRes = await pool.query(
    `SELECT shipment_id, uuid, shipment_order_id, carrier, tracking_number,
            tracking_url, status, shipped_at, delivered_at, canceled_at, created_at
     FROM shipment
     WHERE shipment_id = $1
     LIMIT 1`,
    [id],
  );
  const shipment = shipRes.rows[0];
  if (!shipment) return { error: `shipment ${id} não encontrado` };

  const orderRes = await pool.query(
    `SELECT o.order_id, o.order_number, o.uuid, o.customer_email, o.customer_full_name,
            oa.recipient AS shipping_recipient, oa.given_name AS shipping_given_name,
            oa.family_name AS shipping_family_name
     FROM public."order" o
     LEFT JOIN order_address oa ON oa.order_address_id = o.shipping_address_id
     WHERE o.order_id = $1
     LIMIT 1`,
    [shipment.shipment_order_id],
  );
  const orderRow = orderRes.rows[0];
  if (!orderRow) {
    return { error: `pedido do shipment ${id} não encontrado` };
  }

  const itemsRes = await pool.query(
    `SELECT si.qty, oi.product_name, oi.product_sku
     FROM shipment_item si
     JOIN order_item oi ON oi.order_item_id = si.order_item_id
     WHERE si.shipment_id = $1
     ORDER BY si.shipment_item_id`,
    [id],
  );
  const items = itemsRes.rows.map((r) => ({
    qty: Number(r.qty) || 1,
    name: r.product_name,
    sku: r.product_sku,
  }));

  return { shipment, orderRow, items };
}

/**
 * @param {Date|string|null|undefined} value
 */
function formatDatePt(value) {
  if (!value) return "—";
  try {
    return new Intl.DateTimeFormat("pt-BR", {
      dateStyle: "short",
      timeStyle: "short",
      timeZone: "America/Sao_Paulo",
    }).format(new Date(value));
  } catch {
    return String(value);
  }
}

/**
 * @param {{
 *   shipmentId: number|string,
 *   template: 'shipment-shipped'|'shipment-delivered'|'shipment-canceled',
 *   emailSend: object,
 *   inboxPostgres: object,
 *   store_name?: string,
 *   support_email?: string,
 *   idempotency_key?: string,
 *   to?: string,
 * }} args
 */
export async function sendShipmentNotification(args) {
  const template = args.template;
  const allowed = new Set([
    "shipment-shipped",
    "shipment-delivered",
    "shipment-canceled",
  ]);
  if (!allowed.has(template)) {
    return { error: `template inválido: ${template}` };
  }

  const bundle = await loadShipmentBundle(args.shipmentId);
  if (bundle.error) return { error: bundle.error };

  const { shipment, orderRow, items } = bundle;
  const order =
    (await findOrder(String(orderRow.order_number))) || orderRow;

  const to = args.to || order.customer_email || orderRow.customer_email;
  if (!to) return { error: "pedido sem customer_email" };

  const carrier =
    String(shipment.carrier || "").trim() || "Transportadora padrão";
  const tracking = labelTracking(shipment.tracking_number || "—");
  const fallbackStatus =
    template === "shipment-delivered"
      ? "delivered"
      : template === "shipment-canceled"
        ? "canceled"
        : "shipped";
  const statusLabel = labelShipmentStatus(shipment.status || fallbackStatus);

  const template_vars = {
    store_name: args.store_name || "Acme Commerce",
    support_email: args.support_email || args.emailSend?.from,
    customer_name: resolveCustomerGreetingName({
      ...orderRow,
      ...order,
      shipping_recipient:
        order.shipping_recipient ||
        orderRow.shipping_recipient ||
        orderRow.recipient,
    }),
    customer_email: String(to).toLowerCase(),
    order_number: String(order.order_number || orderRow.order_number),
    order_total:
      order.grand_total != null
        ? formatBrl(order.grand_total)
        : order.total_cents != null
          ? formatBrl(Number(order.total_cents) / 100)
          : "—",
    carrier_name: carrier,
    tracking_code: tracking,
    shipment_status: statusLabel,
    delivered_at: formatDatePt(shipment.delivered_at),
    canceled_at: formatDatePt(shipment.canceled_at),
    items_html: buildItemsHtml(items),
  };

  return sendSupportEmail({
    to: String(to).toLowerCase(),
    template,
    template_vars,
    allow_outbound: true,
    idempotency_key:
      args.idempotency_key ||
      `${template}:${orderRow.order_number}:${shipment.shipment_id}`,
    emailSend: args.emailSend,
    inboxPostgres: args.inboxPostgres,
  });
}
