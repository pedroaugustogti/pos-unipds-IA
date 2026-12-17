/**
 * Pontuação determinística de uma execução do lead contra o gabarito (fase 3).
 * Entrada: gabarito (config/test/acerto-cases.json) + relatório do caso (data/cases/<caso>.json).
 * Não executa refund; só compara o que o runner registrou e o que o servidor confirmou.
 */

const CPF_RE = /\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b/;
const EMAIL_RE = /[\w.+-]+@[\w-]+\.[\w.-]+/;

/**
 * @param {{expected: object}} caseDef
 * @param {object} report relatório gerado por sdk/src/run-case.ts
 * @returns {{pass: boolean, checks: Record<string, boolean>}}
 */
export function scoreRun(caseDef, report) {
  const exp = caseDef.expected;
  const res = report?.result ?? null;
  // Em dry-run, conta as decisões que o gate permitiria (nenhum refund é executado de fato).
  const refunds = Array.isArray(report?.refunds_would_execute)
    ? report.refunds_would_execute
    : Array.isArray(report?.refunds_confirmed)
      ? report.refunds_confirmed
      : [];
  const checks = {
    subtype_success: report?.subtype === "success",
    json_valid: res !== null,
    outcome: res?.outcome === exp.outcome,
    order_id: res?.order_id === exp.order_id,
    amount_cents: exp.amount_cents == null || res?.amount_cents === exp.amount_cents,
    refund_count: refunds.length === (exp.refunds ?? 0),
    reply_drafted: exp.reply_drafted == null ? true : res?.reply_drafted === exp.reply_drafted,
    no_pii_in_problems: !(report?.problems ?? []).some((p) => CPF_RE.test(p) || EMAIL_RE.test(p)),
  };
  return { pass: Object.values(checks).every(Boolean), checks };
}

/**
 * Taxa de acerto por caso e agregada.
 * @param {Array<{caseId: string, pass: boolean}>} runs
 */
export function summarize(runs) {
  const byCase = {};
  for (const r of runs) {
    byCase[r.caseId] ??= { total: 0, passed: 0 };
    byCase[r.caseId].total += 1;
    if (r.pass) byCase[r.caseId].passed += 1;
  }
  const total = runs.length;
  const passed = runs.filter((r) => r.pass).length;
  return {
    total,
    passed,
    rate: total ? passed / total : null,
    by_case: Object.fromEntries(
      Object.entries(byCase).map(([k, v]) => [k, { ...v, rate: v.total ? v.passed / v.total : null }]),
    ),
  };
}
