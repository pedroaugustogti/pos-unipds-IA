import assert from "node:assert/strict";
import { existsSync, mkdtempSync, readFileSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createLogger, hashEmail, redactDeep, redactString } from "../logger.mjs";

// e-mail nunca em claro; hash estável
assert.equal(hashEmail("Alice@Acme.com"), hashEmail("alice@acme.com"));
assert.match(hashEmail("alice@acme.com"), /^eh_[0-9a-f]{12}$/);

// CPF mascarado, segredo removido
{
  const r = redactString("cpf 529.982.247-25 key sk-ant-abcdefghijklmnop");
  assert.doesNotMatch(r, /529\.982\.247-25/);
  assert.doesNotMatch(r, /sk-ant-abcdefghijklmnop/);
  assert.match(r, /\[REDACTED_SECRET\]/);
}

// chaves de e-mail e de segredo
{
  const r = redactDeep({ claimant_email: "joao@loja.com", nested: { api_key: "x" }, msg: "fale com joao@loja.com" });
  assert.match(r.claimant_email, /^eh_/);
  assert.equal(r.nested.api_key, "[REDACTED]");
  assert.doesNotMatch(r.msg, /joao@loja\.com/);
}

// truncamento de strings longas
assert.ok(redactString("a".repeat(1000)).length < 400);

// logger: schema + span com durationMs + nada de PII no arquivo de auditoria
{
  const dir = mkdtempSync(join(tmpdir(), "obs-test-"));
  const audit = join(dir, "run.jsonl");
  try {
    const log = createLogger({ service: "test", caseId: "case.eml", auditPath: audit, echo: false });
    log.info("intake", { eml: "x.eml", claimant_email: "joao@loja.com" });
    const sp = log.span("tool.lookup_order", { tool: "lookup_order", input: { claimant_email: "joao@loja.com", order_id: "ORD-1001" } });
    sp.end("ok", { result_bytes: 42 });
    const lines = readFileSync(audit, "utf8").trim().split("\n").map((l) => JSON.parse(l));
    assert.equal(lines.length, 2);
    for (const e of lines) {
      assert.equal(e.trace_id, log.traceId);
      assert.equal(e.case_id, "case.eml");
      assert.equal(e.service, "test");
      assert.ok(e.span_id && e.parent_span_id);
    }
    assert.equal(lines[1].phase, "tool.lookup_order");
    assert.equal(lines[1].status, "ok");
    assert.equal(typeof lines[1].durationMs, "number");
    assert.equal(lines[1].input.order_id, "ORD-1001");
    const raw = readFileSync(audit, "utf8");
    assert.doesNotMatch(raw, /joao@loja\.com/);
    assert.ok(existsSync(audit));
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

console.log("observability logger tests: ok");
