import assert from "node:assert/strict";
import {
  assertOrderClaimant,
  normalizeEmail,
} from "../../src/lib/order-ownership.mjs";

assert.equal(normalizeEmail("  Foo@Bar.COM "), "foo@bar.com");

{
  const r = assertOrderClaimant(
    { customer_email: "dono@loja.com" },
    "dono@loja.com",
  );
  assert.equal(r.ok, true);
}

{
  const r = assertOrderClaimant(
    { customer_email: "dono@loja.com" },
    "outro@loja.com",
  );
  assert.equal(r.ok, false);
  assert.equal(r.code, "ownership_mismatch");
  assert.match(r.error, /ownership_mismatch/);
  assert.doesNotMatch(r.error, /dono@loja\.com/i);
}

{
  const r = assertOrderClaimant({ customer_email: "dono@loja.com" }, "");
  assert.equal(r.ok, false);
  assert.equal(r.code, "claimant_required");
}

{
  const r = assertOrderClaimant({ customer_email: null }, "a@b.com");
  assert.equal(r.ok, false);
  assert.equal(r.code, "order_email_missing");
}

console.log(JSON.stringify({ ok: true, suite: "order-ownership" }));
