/**
 * Notificação outbound: reembolso realizado (admin Reembolso / order_refunded).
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
  const d = value ? new Date(value) : new Date();
  try {
    return new Intl.DateTimeFormat("pt-BR", {
      dateStyle: "short",
      timeStyle: "short",
      timeZone: "America/Sao_Paulo",
    }).format(d);
  } catch {
    return String(value || "—");
  }
}

/**
 * @param {object} order
 * @param {string|null|undefined} transactionId
 */
function pickRefundTx(order, transactionId) {
  const txs = Array.isArray(order.transactions) ? order.transactions : [];
  if (transactionId) {
    const hit = txs.find(
      (t) => String(t.transaction_id || "") === String(transactionId),
    );
    if (hit) return hit;
  }
  const refunds = txs.filter(
    (t) => String(t.action || t.payment_action || "").toLowerCase() === "refund",
  );
  return refunds[refunds.length - 1] || txs[0] || null;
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
 *   amount?: number|string,
 *   currency?: string,
 *   is_full_refund?: boolean,
 *   transaction_id?: string,
 *   payment_status?: string,
 * }} args
 */
export async function sendPaymentRefunded(args) {
  const order = await findOrder(String(args.orderRef));
  if (!order) {
    return { error: `pedido não encontrado: ${args.orderRef}` };
  }

  const to = args.to || order.customer_email;
  if (!to) return { error: "pedido sem customer_email" };

  const tx = pickRefundTx(order, args.transaction_id);
  const amount =
    args.amount != null
      ? Number(args.amount)
      : tx?.amount_cents != null
        ? Number(tx.amount_cents) / 100
        : order.grand_total != null
          ? Number(order.grand_total)
          : 0;

  const statusLower = String(order.payment_status || "").toLowerCase();
  const isFull =
    typeof args.is_full_refund === "boolean"
      ? args.is_full_refund
      : statusLower.includes("refunded") && !statusLower.includes("partial");

  const paymentStatus =
    args.payment_status || order.payment_status || "refunded";
  const transactionId = String(
    args.transaction_id || tx?.transaction_id || "—",
  );

  const template_vars = {
    store_name: args.store_name || "Acme Commerce",
    support_email: args.support_email || args.emailSend?.from,
    customer_name: resolveCustomerGreetingName(order),
    customer_email: String(to).toLowerCase(),
    order_number: String(order.order_number || order.order_id || ""),
    refund_amount: formatBrl(amount),
    refund_scope: isFull ? "integral" : "parcial",
    refund_scope_label: isFull ? "Reembolso integral" : "Reembolso parcial",
    payment_method: labelPaymentMethod(
      order.payment_method_name || order.payment_method || "—",
    ),
    payment_status: labelPaymentStatus(paymentStatus),
    refunded_at: formatDatePt(tx?.created_at || null),
    transaction_ref: labelTransactionId(transactionId),
    transaction_id: transactionId,
    items_html: buildItemsHtml(order.items || []),
  };

  return sendSupportEmail({
    to: String(to).toLowerCase(),
    template: "payment-refunded",
    template_vars,
    allow_outbound: true,
    idempotency_key:
      args.idempotency_key ||
      `payment-refunded:${template_vars.order_number}:${transactionId}`,
    emailSend: args.emailSend,
    inboxPostgres: args.inboxPostgres,
  });
}
