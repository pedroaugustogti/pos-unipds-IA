/**
 * Notificação outbound: pagamento identificado (admin Capturar pagamento).
 */
import {
  formatBrl,
  labelPaymentMethod,
  labelPaymentStatus,
  labelTransactionId,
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
 * @param {Array<{ qty?: number, name?: string, sku?: string, line_total_cents?: number, unit_cents?: number }>} items
 */
function buildItemsHtml(items) {
  if (!Array.isArray(items) || !items.length) return "<div>—</div>";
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
 * @param {Date|string|null|undefined} value
 */
function formatDatePt(value) {
  if (!value) {
    try {
      return new Intl.DateTimeFormat("pt-BR", {
        dateStyle: "short",
        timeStyle: "short",
        timeZone: "America/Sao_Paulo",
      }).format(new Date());
    } catch {
      return "—";
    }
  }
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
 * @param {object} order findOrder DTO
 */
function pickCaptureRef(order) {
  const txs = Array.isArray(order.transactions) ? order.transactions : [];
  const capture = txs.find(
    (t) => String(t.action || t.payment_action || "").toLowerCase() === "capture",
  );
  const tx = capture || txs[0];
  return labelTransactionId(tx?.transaction_id || "—");
}

/**
 * @param {{
 *   orderRef: number|string,
 *   emailSend: object,
 *   inboxPostgres: object,
 *   store_name?: string,
 *   support_email?: string,
 *   idempotency_key?: string,
 *   to?: string,
 *   payment_status?: string,
 * }} args
 */
export async function sendPaymentIdentified(args) {
  const order = await findOrder(String(args.orderRef));
  if (!order) {
    return { error: `pedido não encontrado: ${args.orderRef}` };
  }

  const to = args.to || order.customer_email;
  if (!to) return { error: "pedido sem customer_email" };

  const grand =
    order.grand_total != null
      ? Number(order.grand_total)
      : order.total_cents != null
        ? Number(order.total_cents) / 100
        : 0;

  const paymentStatus =
    args.payment_status || order.payment_status || "paid";

  const template_vars = {
    store_name: args.store_name || "Acme Commerce",
    support_email: args.support_email || args.emailSend?.from,
    customer_name: resolveCustomerGreetingName(order),
    customer_email: String(to).toLowerCase(),
    order_number: String(order.order_number || order.order_id || ""),
    order_total: formatBrl(grand),
    payment_method: labelPaymentMethod(
      order.payment_method_name || order.payment_method || "—",
    ),
    payment_status: labelPaymentStatus(paymentStatus),
    paid_at: formatDatePt(null),
    transaction_ref: pickCaptureRef(order),
    items_html: buildItemsHtml(order.items || []),
  };

  return sendSupportEmail({
    to: String(to).toLowerCase(),
    template: "payment-identified",
    template_vars,
    allow_outbound: true,
    idempotency_key:
      args.idempotency_key ||
      `payment-identified:${template_vars.order_number}:${paymentStatus}`,
    emailSend: args.emailSend,
    inboxPostgres: args.inboxPostgres,
  });
}
