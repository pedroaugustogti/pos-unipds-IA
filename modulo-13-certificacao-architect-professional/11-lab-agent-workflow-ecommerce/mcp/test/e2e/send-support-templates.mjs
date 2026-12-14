#!/usr/bin/env node
/**
 * Dispara send_email com template de suporte (reply) para email_id inbound live.
 * Uso: node mcp/test/e2e/send-support-templates.mjs <emailId> <template> [order]
 */
import { loadLabEnv } from "../../../lib/load-lab-env.mjs";
import { findLabRoot, loadMcpConfig } from "../../src/config/load-config.mjs";
import { initEvershopPool, getEvershopPool } from "../../src/db/pool.mjs";
import { sendSupportEmail } from "../../src/domain/email-dispatch.mjs";
import { findOrder, verifyPayment } from "../../src/domain/orders.mjs";
import { reportDeliveryDelay } from "../../src/domain/support-cases.mjs";

const root = findLabRoot();
loadLabEnv(root);
const config = await loadMcpConfig(root);
initEvershopPool(config);

const emailId = process.argv[2];
const template = process.argv[3];
const orderNumber = process.argv[4] || "10001";
if (!emailId || !template) {
  console.error(
    "usage: send-support-templates.mjs <emailId> <template> [order]",
  );
  process.exit(1);
}

const order = await findOrder(orderNumber);
if (!order) {
  console.error("order not found", orderNumber);
  process.exit(1);
}

const base = {
  store_name: "Acme Commerce",
  support_email: "suporte@guardiaofamilia.com.br",
  customer_name: "Pedro Augusto de Oliveira",
  customer_email: "pedroaugusto.gti@gmail.com",
  order_number: String(order.order_number || orderNumber),
};

let template_vars = { ...base };

if (template === "support-delivery") {
  const delay = await reportDeliveryDelay({
    order_id: orderNumber,
    claimant_email: order.customer_email || base.customer_email,
    claimed_delay_days: 3,
    customer_note: "atraso eval templates",
    idempotency_key: `tpl-delay-${orderNumber}`,
    deliverySlaDays: config.support.deliverySlaDays,
  });
  if (delay?.error) {
    console.error(delay);
    process.exit(1);
  }
  template_vars = {
    ...base,
    shipment_status: order.shipment_status || "pending",
    assessment: delay.assessment || "awaiting_fulfillment",
    sla_days: String(delay.delivery_sla_days ?? config.support.deliverySlaDays),
    tracking_code: "—",
    case_id: delay.case_id || `delay-${orderNumber}`,
    support_message:
      "Recebemos sua reclamação de atraso. Seu pedido ainda aguarda envio; prazo SLA de 7 dias a partir da compra.",
  };
} else if (template === "support-refund") {
  template_vars = {
    ...base,
    refund_status: "under_review",
    refund_amount: String((order.total_cents ?? 5490) / 100),
    refund_reason: "solicitacao_cliente",
    case_id: `refund-${orderNumber}`,
    support_message:
      "Recebemos seu pedido de reembolso. Vamos analisar e retornar com a confirmação. Não processamos o estorno automático neste passo.",
  };
} else if (template === "support-payment") {
  const pay = await verifyPayment(orderNumber);
  template_vars = {
    ...base,
    payment_method: order.payment_method || "cod",
    payment_status:
      pay?.payment_status_raw || order.payment_status || "cod_pending",
    payment_amount: String((order.total_cents ?? 5490) / 100),
    payment_transaction_id: pay?.transaction_id || "—",
    case_id: `pay-${orderNumber}`,
    support_message:
      "Seu pedido está com pagamento na entrega. Status atual: cod_pending — o pagamento é confirmado no recebimento.",
  };
} else {
  console.error("unknown template", template);
  process.exit(1);
}

const result = await sendSupportEmail({
  to: "pedroaugusto.gti@gmail.com",
  template,
  template_vars,
  email_id: emailId,
  idempotency_key: `tpl-labels-${template}-${emailId}`,
  inboxPostgres: config.inboxPostgres,
  emailSend: config.emailSend,
});

console.log(JSON.stringify(result, null, 2));
await getEvershopPool().end().catch(() => undefined);
process.exit(result?.error || result?.status === "error" ? 1 : 0);
