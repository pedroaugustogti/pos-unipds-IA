/**
 * Confirmação de compra → template purchase-confirmation.
 */
import {
  formatBrl,
  labelPaymentMethod,
  labelPaymentStatus,
  resolveCustomerGreetingName,
} from "../lib/email-labels.mjs";
import { sendPurchaseConfirmationEmail } from "./email-dispatch.mjs";

/**
 * @param {Array<{ qty?: number, name?: string, sku?: string, line_total_cents?: number, unit_cents?: number }>} items
 */
function buildItemsHtml(items) {
  if (!Array.isArray(items) || !items.length) {
    return "<div>—</div>";
  }
  return items
    .map((it) => {
      const qty = Number(it.qty) || 1;
      const name = String(it.name || it.sku || "item");
      const line =
        it.line_total_cents != null
          ? Number(it.line_total_cents) / 100
          : it.unit_cents != null
            ? (Number(it.unit_cents) / 100) * qty
            : null;
      const price = line != null ? ` — ${formatBrl(line)}` : "";
      return `<div style="padding:4px 0;border-bottom:1px solid #e5e7eb;">${qty}× ${escapeHtml(name)}${price}</div>`;
    })
    .join("");
}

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
 * @param {object} order findOrder DTO
 * @param {{ store_name?: string, support_email?: string }} [opts]
 */
function orderToPurchaseVars(order, opts = {}) {
  const items = order.items || [];
  const created =
    order.placed_at || order.created_at || new Date().toISOString();
  let orderDate = String(created);
  try {
    orderDate = new Intl.DateTimeFormat("pt-BR", {
      dateStyle: "short",
      timeStyle: "short",
      timeZone: "America/Sao_Paulo",
    }).format(new Date(created));
  } catch {
    /* keep raw */
  }

  const grand =
    order.grand_total != null
      ? Number(order.grand_total)
      : order.total_cents != null
        ? Number(order.total_cents) / 100
        : 0;

  return {
    store_name: opts.store_name || "Acme Commerce",
    support_email: opts.support_email || "suporte@guardiaofamilia.com.br",
    customer_name: resolveCustomerGreetingName(order),
    customer_email: order.customer_email || "",
    order_number: String(order.order_number || order.order_id || ""),
    order_date: orderDate,
    order_total: formatBrl(grand),
    payment_method: labelPaymentMethod(
      order.payment_method_name || order.payment_method || "—",
    ),
    payment_status: labelPaymentStatus(order.payment_status || "—"),
    items_html: buildItemsHtml(items),
  };
}

/**
 * @param {{
 *   order: object,
 *   emailSend: object,
 *   inboxPostgres: object,
 *   store_name?: string,
 *   support_email?: string,
 *   idempotency_key?: string,
 *   to?: string,
 * }} args
 */
export async function sendOrderPurchaseConfirmation(args) {
  const to = args.to || args.order?.customer_email;
  if (!to) {
    return { error: "pedido sem customer_email" };
  }
  const template_vars = orderToPurchaseVars(args.order, {
    store_name: args.store_name,
    support_email: args.support_email || args.emailSend?.from,
  });
  return sendPurchaseConfirmationEmail({
    to: String(to).toLowerCase(),
    template_vars,
    emailSend: args.emailSend,
    inboxPostgres: args.inboxPostgres,
    idempotency_key:
      args.idempotency_key ||
      `purchase-${template_vars.order_number}-${String(to).replace(/[^a-zA-Z0-9.@_-]/g, "-")}`,
  });
}
