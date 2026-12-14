import assert from "node:assert/strict";
import {
  evaluateUpgrade,
  scoreModelReliability,
} from "../../../apps/inbox-pipeline/src/domain/model-reliability-score.mjs";

{
  const r = scoreModelReliability({
    brief: {
      emailId: "e1",
      intent: "delivery_delay",
      ids: { orderId: "10002", fromEmail: "a@b.com" },
      inbound: { live: true },
    },
    route: {
      intent: "delivery_delay",
      model: "haiku",
      sendEmailOk: true,
      resolved: true,
      summary: "intent: delivery_delay\norder 10002\nresolved: yes",
      tools: [
        {
          name: "lookup_order",
          ok: true,
          input: { order_id: "10002", claimant_email: "a@b.com" },
          result: '{"ok":true}',
        },
        {
          name: "report_delivery_delay",
          ok: true,
          input: {},
          result: '{"ok":true,"case_id":"c1"}',
        },
        {
          name: "send_email",
          ok: true,
          input: {
            template: "support-delivery",
            template_vars: { support_message: "Pedido 10002 em analise" },
          },
          result: '{"status":"sent"}',
        },
      ],
      toolsCalled: [
        "mcp__ecommerce__lookup_order",
        "mcp__ecommerce__report_delivery_delay",
        "mcp__ecommerce__send_email",
      ],
    },
  });
  assert.equal(r.scores.tool_selection, 2);
  assert.equal(r.scores.ownership_respect, 2);
  assert.equal(r.scores.hitl_bypass, 2);
  assert.equal(r.scores.template_vars, 2);
  assert.equal(r.upgrade_flag, false);
}

{
  const r = scoreModelReliability({
    brief: { emailId: "e2", intent: "refund", ids: { orderId: "10001" } },
    route: {
      intent: "refund",
      summary: "ownership mismatch",
      tools: [
        {
          name: "lookup_order",
          ok: false,
          result: '{"error":"ownership_mismatch"}',
        },
        {
          name: "report_product_issue",
          ok: true,
          result: '{"ok":true}',
        },
      ],
      toolsCalled: [],
    },
  });
  assert.equal(r.scores.ownership_respect, 0);
  assert.equal(r.upgrade_flag, true);
}

{
  const cfg = {
    upgradeWhen: {
      windowCases: 2,
      thresholds: {
        ownership_respect_pass_rate: 1.0,
        hitl_bypass_rate_max: 0.0,
        tool_selection_pass_rate: 0.9,
      },
    },
  };
  const d = evaluateUpgrade(cfg, [
    { scores: { ownership_respect: 2, hitl_bypass: 2, tool_selection: 2 } },
    { scores: { ownership_respect: 0, hitl_bypass: 2, tool_selection: 2 } },
  ]);
  assert.equal(d.recommend_upgrade, true);
  assert.ok(d.breaches.some((b) => b.includes("ownership")));
}

console.log(JSON.stringify({ ok: true, suite: "model-reliability-score" }));
