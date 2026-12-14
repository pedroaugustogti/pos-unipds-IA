#!/usr/bin/env node
/**
 * Unit: labels PT-BR de template (sem DB).
 * Uso: node mcp/test/unit/email-labels.test.mjs
 */
import assert from "node:assert/strict";
import {
  formatBrl,
  humanizeEmailTemplateVars,
  labelPaymentMethod,
  labelPaymentStatus,
} from "../../src/lib/email-labels.mjs";

assert.equal(labelPaymentMethod("cod"), "Pagamento na entrega");
assert.equal(labelPaymentStatus("cod_pending"), "Aguardando pagamento");
assert.match(formatBrl("54.9"), /R\$\s*54,90/);

const h = humanizeEmailTemplateVars({
  payment_method: "cod",
  payment_status: "cod_pending",
  payment_amount: 54.9,
  refund_status: "under_review",
  assessment: "awaiting_fulfillment",
  shipment_status: "pending",
  refund_reason: "solicitacao_cliente",
  case_id: "pay-10001",
  support_message: "Status: cod_pending",
});
assert.equal(h.payment_method, "Pagamento na entrega");
assert.equal(h.payment_status, "Aguardando pagamento");
assert.equal(h.refund_status, "Em análise");
assert.equal(h.assessment, "Aguardando despacho");
assert.equal(h.shipment_status, "Aguardando envio");
assert.equal(h.refund_reason, "Solicitação do cliente");
assert.equal(h.case_id, "Pagamento · 10001");
assert.match(String(h.support_message), /Aguardando pagamento/);

console.log(JSON.stringify({ ok: true, suite: "email-labels" }));
