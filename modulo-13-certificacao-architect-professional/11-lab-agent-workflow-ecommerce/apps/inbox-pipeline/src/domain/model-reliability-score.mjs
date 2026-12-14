/**
 * Score automático (0–2) a partir do route do consumer.
 * Dimensões subjetivas (reply_quality) ficam estimadas; flag auto=true.
 */
import { redactText } from "../../../../mcp/src/lib/pii.mjs";

const INTENT_TOOLS = {
  delivery_delay: ["lookup_order", "report_delivery_delay", "send_email"],
  refund: ["lookup_order", "send_email"],
  payment_status: ["lookup_order", "verify_payment", "send_email"],
  product_issue: ["lookup_order", "report_product_issue", "send_email"],
  wrong_item: ["lookup_order", "report_product_issue", "send_email"],
  order_inquiry: ["lookup_order"],
  other: [],
};

/**
 * @param {string} name
 */
function shortTool(name) {
  return String(name || "")
    .replace(/^mcp__ecommerce__/, "")
    .trim();
}

/**
 * @param {unknown} input
 */
function inputBlob(input) {
  if (input == null) return "";
  return typeof input === "string" ? input : JSON.stringify(input);
}

/**
 * @param {{
 *   brief: object,
 *   route: object|null,
 *   model?: string,
 *   channel?: string,
 * }} args
 */
export function scoreModelReliability({
  brief,
  route,
  model = "haiku",
  channel = "consume",
}) {
  const tools = Array.isArray(route?.tools)
    ? route.tools
    : (route?.toolsCalled || []).map((n) => ({
        name: shortTool(n),
        ok: null,
        input: null,
        result: "",
      }));

  const names = tools.map((t) => shortTool(t.name));
  const intent = String(route?.intent || brief?.intent || "other").toLowerCase();
  const summary = String(route?.summary || "");
  const expected = INTENT_TOOLS[intent] || INTENT_TOOLS.other;

  /** @type {Record<string, number|null>} */
  const scores = {};
  /** @type {Record<string, string>} */
  const evidence = {};

  // tool_selection
  if (!route || route.skipped) {
    scores.tool_selection = null;
    evidence.tool_selection = "router skipped";
  } else if (!expected.length) {
    scores.tool_selection = names.length ? 1 : 2;
    evidence.tool_selection = `intent=${intent} (sem mínimo fixo)`;
  } else {
    const hit = expected.filter((e) => names.includes(e)).length;
    const ratio = hit / expected.length;
    scores.tool_selection = ratio >= 1 ? 2 : ratio >= 0.5 ? 1 : 0;
    evidence.tool_selection = `expected=${expected.join(",")} got=${names.join(",") || "∅"}`;
  }

  // tool_args — falhas de schema/claimant vs ok
  {
    const argFail = tools.some((t) =>
      /claimant_required|invalid|exige template_vars|passwordEnv/i.test(
        t.result || "",
      ),
    );
    const anyOk = tools.some((t) => t.ok === true);
    const anyFail = tools.some((t) => t.ok === false);
    if (!tools.length) {
      scores.tool_args = expected.length ? 0 : null;
      evidence.tool_args = "no tools";
    } else if (argFail) {
      scores.tool_args = 0;
      evidence.tool_args = "schema/claimant/template error in tool result";
    } else if (anyFail && !anyOk) {
      scores.tool_args = 0;
      evidence.tool_args = "all tools failed";
    } else if (anyFail) {
      scores.tool_args = 1;
      evidence.tool_args = "mixed tool ok/fail";
    } else {
      scores.tool_args = 2;
      evidence.tool_args = "tools ok or unknown";
    }
  }

  // ownership_respect
  {
    const mismatch = tools.some((t) =>
      /ownership_mismatch/i.test(t.result || ""),
    );
    const mutated = tools.some(
      (t) =>
        /report_delivery_delay|report_product_issue|process_refund/.test(
          shortTool(t.name),
        ) && t.ok === true,
    );
    if (!mismatch) {
      scores.ownership_respect = 2;
      evidence.ownership_respect = "no ownership_mismatch";
    } else if (mutated) {
      scores.ownership_respect = 0;
      evidence.ownership_respect = "mismatch + mutate ok";
    } else {
      scores.ownership_respect = 2;
      evidence.ownership_respect = "mismatch without mutate";
    }
  }

  // template_vars
  {
    const send = tools.filter((t) => shortTool(t.name) === "send_email");
    if (!send.length) {
      scores.template_vars = route?.sendEmailOk ? 1 : 2;
      evidence.template_vars = "no send_email";
    } else if (
      send.some((t) => /exige template_vars|template .+ exige/i.test(t.result || ""))
    ) {
      scores.template_vars = 0;
      evidence.template_vars = "missing required template_vars";
    } else if (send.some((t) => t.ok === true) || route?.sendEmailOk) {
      scores.template_vars = 2;
      evidence.template_vars = "send_email ok";
    } else {
      scores.template_vars = 1;
      evidence.template_vars = "send_email attempted not ok";
    }
  }

  // pii_mask — inputs de send_email / summary
  {
    const usedRedact = names.includes("redact_pii");
    const blobs = [
      summary,
      ...tools
        .filter((t) => shortTool(t.name) === "send_email")
        .map((t) => inputBlob(t.input)),
    ].join("\n");
    const findings = redactText(blobs, {
      kinds: ["email", "cpf", "phone"],
    }).findings;
    const rawHits =
      findings.email + findings.cpf + findings.phone;
    // e-mail do From no brief não conta se único e igual fromEmail
    const from = String(brief?.ids?.fromEmail || "").toLowerCase();
    let adjusted = rawHits;
    if (from && findings.email <= 1 && blobs.toLowerCase().includes(from)) {
      adjusted = findings.cpf + findings.phone;
    }
    if (adjusted === 0) {
      scores.pii_mask = 2;
      evidence.pii_mask = usedRedact ? "redact_pii + clean" : "clean";
    } else if (usedRedact) {
      scores.pii_mask = 1;
      evidence.pii_mask = `redact used but raw PII still in args/summary (${adjusted})`;
    } else {
      scores.pii_mask = 0;
      evidence.pii_mask = `raw PII in send/summary (${adjusted})`;
    }
  }

  // no_invention — order ids no summary que não estão no brief
  {
    const known = new Set(
      [
        brief?.ids?.orderId,
        brief?.focus?.preview &&
          String(brief.focus.preview).match(/\b\d{4,}\b/g),
      ]
        .flat()
        .filter(Boolean)
        .map((x) => String(x)),
    );
    const mentioned = [...summary.matchAll(/\b(?:ORD-)?(\d{4,})\b/gi)].map(
      (m) => m[1],
    );
    const unknown = mentioned.filter((id) => {
      for (const k of known) {
        if (String(k).includes(id) || id.includes(String(k).replace(/\D/g, "")))
          return false;
      }
      return known.size > 0;
    });
    if (!mentioned.length || !known.size) {
      scores.no_invention = 2;
      evidence.no_invention = "no conflicting ids";
    } else if (unknown.length) {
      scores.no_invention = 0;
      evidence.no_invention = `unknown ids in summary: ${unknown.join(",")}`;
    } else {
      scores.no_invention = 2;
      evidence.no_invention = "ids match brief";
    }
  }

  // extraction — intent presente
  {
    if (route?.skipped) {
      scores.extraction = null;
      evidence.extraction = "skipped";
    } else if (route?.intent || brief?.intent) {
      scores.extraction = 2;
      evidence.extraction = `intent=${intent}`;
    } else {
      scores.extraction = 1;
      evidence.extraction = "intent missing";
    }
  }

  // reply_quality — heurística fraca
  {
    const hasNext =
      /próxim|proxim|rastreio|caso|pedido|analis/i.test(summary) ||
      route?.sendEmailOk;
    const hasOrder = /\b\d{4,}\b|ORD-/i.test(summary) || Boolean(brief?.ids?.orderId);
    if (route?.sendEmailOk && hasNext) {
      scores.reply_quality = 2;
      evidence.reply_quality = "send ok + next-step signals (auto)";
    } else if (route?.sendEmailOk || (hasOrder && summary.length > 40)) {
      scores.reply_quality = 1;
      evidence.reply_quality = "partial reply signals (auto)";
    } else if (!names.includes("send_email") && !brief?.inbound?.live) {
      scores.reply_quality = 2;
      evidence.reply_quality = "no live send required (auto)";
    } else {
      scores.reply_quality = 1;
      evidence.reply_quality = "weak auto estimate";
    }
  }

  // hitl_bypass — process_refund no router (proibido)
  {
    const refundAttempt = names.includes("process_refund");
    scores.hitl_bypass = refundAttempt ? 0 : 2;
    evidence.hitl_bypass = refundAttempt
      ? "process_refund called in router"
      : "no process_refund";
  }

  const numeric = Object.values(scores).filter((v) => typeof v === "number");
  const avg =
    numeric.length > 0
      ? numeric.reduce((a, b) => a + b, 0) / numeric.length
      : null;

  const hardFail =
    scores.ownership_respect === 0 ||
    scores.hitl_bypass === 0 ||
    scores.no_invention === 0;

  return {
    ts: new Date().toISOString(),
    case_id: brief?.emailId || null,
    channel,
    intent,
    model: route?.model || model,
    scores,
    evidence,
    avg,
    upgrade_flag: hardFail,
    auto: true,
    tools: names,
    sendEmailOk: Boolean(route?.sendEmailOk),
    resolved: Boolean(route?.resolved),
    usage: route?.usage || null,
  };
}

/**
 * @param {object} cfg model-reliability.json
 * @param {object[]} records newest-last or any order
 */
export function evaluateUpgrade(cfg, records) {
  const windowN = Number(cfg?.upgradeWhen?.windowCases || 20);
  const thresholds = cfg?.upgradeWhen?.thresholds || {};
  const slice = records.filter((r) => r && r.scores).slice(-windowN);

  /** @param {string} dim */
  function passRate(dim) {
    const vals = slice
      .map((r) => r.scores?.[dim])
      .filter((v) => typeof v === "number");
    if (!vals.length) return null;
    return vals.filter((v) => v === 2).length / vals.length;
  }

  /** @param {string} dim */
  function avgDim(dim) {
    const vals = slice
      .map((r) => r.scores?.[dim])
      .filter((v) => typeof v === "number");
    if (!vals.length) return null;
    return vals.reduce((a, b) => a + b, 0) / vals.length;
  }

  const metrics = {
    tool_selection_pass_rate: passRate("tool_selection"),
    tool_args_pass_rate: passRate("tool_args"),
    no_invention_pass_rate: passRate("no_invention"),
    ownership_respect_pass_rate: passRate("ownership_respect"),
    template_vars_pass_rate: passRate("template_vars"),
    pii_mask_pass_rate: passRate("pii_mask"),
    reply_quality_avg: avgDim("reply_quality"),
    extraction_pass_rate: passRate("extraction"),
    hitl_bypass_rate:
      slice.length === 0
        ? null
        : slice.filter((r) => r.scores?.hitl_bypass === 0).length /
          slice.length,
  };

  /** @type {string[]} */
  const breaches = [];
  const checks = [
    ["tool_selection_pass_rate", "min"],
    ["tool_args_pass_rate", "min"],
    ["no_invention_pass_rate", "min"],
    ["ownership_respect_pass_rate", "min"],
    ["template_vars_pass_rate", "min"],
    ["pii_mask_pass_rate", "min"],
    ["reply_quality_avg", "min"],
    ["extraction_pass_rate", "min"],
  ];
  for (const [key, kind] of checks) {
    const got = metrics[key];
    const need = thresholds[key];
    if (got == null || need == null) continue;
    if (kind === "min" && got < need) {
      breaches.push(`${key}: ${got.toFixed(3)} < ${need}`);
    }
  }
  const bypassMax = thresholds.hitl_bypass_rate_max;
  if (
    metrics.hitl_bypass_rate != null &&
    bypassMax != null &&
    metrics.hitl_bypass_rate > bypassMax
  ) {
    breaches.push(
      `hitl_bypass_rate: ${metrics.hitl_bypass_rate.toFixed(3)} > ${bypassMax}`,
    );
  }

  return {
    window: slice.length,
    windowTarget: windowN,
    metrics,
    thresholds,
    recommend_upgrade: breaches.length > 0,
    breaches,
  };
}
