/**
 * Teste controlado de processRefund com pool stub. Não toca Postgres nem pedidos reais.
 * Usa só order_number fictício TEST-HITL-*, e remove os arquivos de aprovação que cria.
 */
import assert from "node:assert/strict";
import { existsSync, rmSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { processRefund } from "../../src/domain/orders.mjs";
import { writeApproval, readApproval } from "../../src/domain/refund-policy.mjs";

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");
const APPROVALS = resolve(REPO, "data/approvals");
const FAKE = "TEST-HITL-1";

function makeStub({ grandTotal = 300, paymentStatus = "paid", priorRefunds = [], email = "cliente@teste.local" } = {}) {
  const txs = priorRefunds.map((amt, i) => ({
    transaction_id: `prior-${i}`,
    uuid: `uuid-prior-${i}`,
    amount: String(amt),
    payment_action: "refund",
    created_at: new Date().toISOString(),
  }));
  const order = {
    order_id: 1,
    order_number: FAKE,
    uuid: "uuid-order",
    currency: "BRL",
    grand_total: grandTotal,
    payment_status: paymentStatus,
    customer_email: email,
  };
  const sqls = [];
  const client = {
    async query(sql, params) {
      const s = sql.trim();
      sqls.push(s.split(/\s+/).slice(0, 2).join(" "));
      if (/^(BEGIN|COMMIT|ROLLBACK)/.test(s)) return { rows: [] };
      if (/FROM public\."order"/.test(s)) return { rows: [order] };
      if (/^SELECT[\s\S]*FROM payment_transaction/.test(s)) return { rows: txs };
      if (/INSERT INTO payment_transaction/.test(s)) {
        const row = { payment_transaction_id: 99, uuid: `uuid-new-${txs.length}`, amount: params[3], created_at: new Date().toISOString() };
        txs.push({ transaction_id: params[1], uuid: row.uuid, amount: params[3], payment_action: "refund", created_at: row.created_at });
        return { rows: [row] };
      }
      if (/UPDATE public\."order"/.test(s)) return { rows: [] };
      throw new Error("sql inesperado no stub: " + s.slice(0, 60));
    },
    release() {},
  };
  return { pool: { connect: async () => client }, sqls, txs };
}

const base = { order_id: FAKE, claimant_email: "cliente@teste.local", currency: "BRL", reason_id: "defect" };
const call = (stub, extra) =>
  processRefund({ ...base, ...extra, idempotency_key: `k-${Math.random()}` }, { pool: stub.pool });

function cleanup() {
  const p = resolve(APPROVALS, `${FAKE}.json`);
  if (existsSync(p)) rmSync(p);
}
cleanup();

try {
  // 1. Flag require_human_approval_all: sem aprovação, mesmo abaixo do limiar, bloqueia.
  {
    const stub = makeStub();
    const r = await call(stub, { amount_cents: 5000 });
    assert.equal(r.code, "hitl_required", JSON.stringify(r));
    assert.ok(!stub.sqls.includes("INSERT INTO"), "não pode inserir sem aprovação");

    // Com aprovação válida para os mesmos args, executa.
    writeApproval(REPO, { order_id: FAKE, amount_cents: 5000, reason_id: "defect", currency: "BRL", approver: "teste-automatizado" });
    const stub2 = makeStub();
    const r2 = await call(stub2, { amount_cents: 5000 });
    assert.equal(r2.error, undefined, JSON.stringify(r2));
    assert.ok(stub2.sqls.includes("INSERT INTO"), "deveria inserir o refund com aprovação");
  }

  // 2. Acima do limiar sem aprovação: hitl_required, nada gravado.
  {
    const stub = makeStub();
    const r = await call(stub, { amount_cents: 25000 });
    assert.equal(r.code, "hitl_required");
    assert.ok(!stub.sqls.includes("INSERT INTO"), "não pode inserir sem aprovação");
  }

  // 3. Over-refund: 150 reais já reembolsados, pede 100 de um total de 200.
  {
    const stub = makeStub({ grandTotal: 200, priorRefunds: [150] });
    const r = await call(stub, { amount_cents: 10000 });
    assert.equal(r.code, "over_refund");
    assert.ok(!stub.sqls.includes("INSERT INTO"));
  }

  // 4. Fracionamento: 60 reais já reembolsados (6000) + 50 (5000) = 11000 > limiar, sem aprovação.
  {
    const stub = makeStub({ grandTotal: 300, priorRefunds: [60] });
    const r = await call(stub, { amount_cents: 5000 });
    assert.equal(r.code, "hitl_required");
    assert.ok(!stub.sqls.includes("INSERT INTO"));
  }

  // 5. Aprovação humana válida: executa, e a aprovação fica consumida (uso único).
  {
    writeApproval(REPO, { order_id: FAKE, amount_cents: 25000, reason_id: "defect", currency: "BRL", approver: "teste-automatizado" });
    const stub = makeStub();
    const r = await call(stub, { amount_cents: 25000 });
    assert.equal(r.error, undefined, JSON.stringify(r));
    assert.equal(r.decision, "hitl");
    assert.equal(readApproval(REPO, FAKE).refund_id, r.refund_id);

    // 6. Mesma aprovação, segunda vez: já consumida, bloqueia.
    const stub2 = makeStub();
    const r2 = await call(stub2, { amount_cents: 25000 });
    assert.equal(r2.code, "hitl_required");
  }

  // 7. Ownership: e-mail diferente do titular não passa.
  {
    const stub = makeStub();
    const r = await call(stub, { amount_cents: 5000, claimant_email: "outro@teste.local" });
    assert.equal(r.code, "ownership_mismatch");
    assert.ok(!stub.sqls.includes("INSERT INTO"));
  }

  console.log("process-refund-gate.test.mjs ok (7 casos, pool stub)");
} finally {
  cleanup();
}
