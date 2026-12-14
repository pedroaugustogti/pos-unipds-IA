/**
 * Chaves de idempotência compartilhadas entre tools MCP.
 */
import { createHash } from "node:crypto";

export function refundKey({ order_id, reason_id, amount_cents }) {
  return (
    "refund:" +
    createHash("sha256")
      .update(`${order_id}|${reason_id}|${amount_cents}`)
      .digest("hex")
  );
}

export function deliveryKey({ order_id, claimed_delay_days, customer_note }) {
  return (
    "delivery:" +
    createHash("sha256")
      .update(
        `${order_id}|${claimed_delay_days ?? ""}|${customer_note ?? ""}`,
      )
      .digest("hex")
      .slice(0, 24)
  );
}

export function productIssueKey({ order_id, issue_type, sku, qty }) {
  return (
    "product:" +
    createHash("sha256")
      .update(`${order_id}|${issue_type}|${sku ?? ""}|${qty ?? ""}`)
      .digest("hex")
      .slice(0, 24)
  );
}
