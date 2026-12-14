import assert from "node:assert/strict";
import {
  maskCpf,
  maskEmail,
  maskPhone,
  redactFields,
  redactText,
} from "../../src/lib/pii.mjs";

assert.equal(maskEmail("alice@acme.com"), "a****@a***.com");
assert.equal(maskEmail("alice@acme.com", "redact"), "[EMAIL]");

assert.equal(maskCpf("529.982.247-25"), "***.***.***-25");
assert.equal(maskCpf("52998224725", "redact"), "[CPF]");

assert.match(maskPhone("(11) 98765-4321"), /\(11\) \*{5}-4321/);

{
  const r = redactText(
    "Cliente joao@loja.com CPF 529.982.247-25 tel (11) 98765-4321",
  );
  assert.match(r.text, /j\*{3}@l\*\*\*\.com/);
  assert.match(r.text, /\*\*\*\.\*\*\*\.\*\*\*-25/);
  assert.doesNotMatch(r.text, /joao@loja\.com/i);
  assert.doesNotMatch(r.text, /529\.982\.247-25/);
  assert.equal(r.findings.email, 1);
  assert.equal(r.findings.cpf, 1);
  assert.equal(r.findings.phone, 1);
}

{
  const r = redactFields(
    { email: "dono@loja.com", cpf: "52998224725", note: "ok" },
    { mode: "mask" },
  );
  assert.equal(r.fields.email, "d***@l***.com");
  assert.equal(r.fields.cpf, "***.***.***-25");
  assert.equal(r.fields.note, "ok");
}

{
  const r = redactText("pedido 10005 sem PII", { kinds: ["email"] });
  assert.equal(r.text, "pedido 10005 sem PII");
  assert.equal(r.findings.email, 0);
}

console.log(JSON.stringify({ ok: true, suite: "pii" }));
