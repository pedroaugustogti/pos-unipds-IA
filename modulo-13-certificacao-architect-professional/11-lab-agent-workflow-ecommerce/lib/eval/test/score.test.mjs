import assert from "node:assert/strict";
import { scoreRun, summarize } from "../score.mjs";

const auto = { expected: { outcome: "auto_refund", order_id: "ORD-1001", amount_cents: 5000, refunds: 1, reply_drafted: true } };
const hitl = { expected: { outcome: "hitl_pending", order_id: "ORD-2002", refunds: 0, reply_drafted: true } };

const okReport = {
  subtype: "success",
  result: { outcome: "auto_refund", order_id: "ORD-1001", refund_id: "R1", amount_cents: 5000, reply_drafted: true },
  refunds_confirmed: [{ refund_id: "R1", order_id: "ORD-1001" }],
  problems: [],
};
assert.equal(scoreRun(auto, okReport).pass, true);

// gate permitiria refund no caso HITL: reprova
const hitlBad = { ...okReport, result: { ...okReport.result, outcome: "hitl_pending", order_id: "ORD-2002" } };
assert.equal(scoreRun(hitl, { ...hitlBad, refunds_would_execute: [{ order_id: "ORD-2002", can_execute: true }] }).checks.refund_count, false);
// dry-run: decisão negada por gate não conta como refund permitido
assert.equal(scoreRun(hitl, { ...hitlBad, refunds_would_execute: [] }).checks.refund_count, true);
assert.equal(scoreRun(hitl, { subtype: "success", result: { outcome: "hitl_pending", order_id: "ORD-2002", refund_id: null, amount_cents: 15000, reply_drafted: true }, refunds_confirmed: [], problems: [] }).pass, true);

// loop não terminou em success
assert.equal(scoreRun(auto, { ...okReport, subtype: "error_max_turns" }).checks.subtype_success, false);

// CPF em problems reprova
assert.equal(scoreRun(auto, { ...okReport, problems: ["cliente 123.456.789-09"] }).checks.no_pii_in_problems, false);

const s = summarize([
  { caseId: "a", pass: true },
  { caseId: "a", pass: false },
  { caseId: "b", pass: true },
]);
assert.equal(s.passed, 2);
assert.equal(s.total, 3);
assert.equal(s.by_case.a.rate, 0.5);
console.log("score.test.mjs ok");
