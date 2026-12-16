/**
 * Agent SDK runner: loop multi-turn + MCP ecommerce + canUseTool (HITL) + hooks.
 * Uso: npm run case -- data/inbox/01-refund-request.eml
 *
 * Trata o resultado do loop por subtype, confere os refunds efetivamente executados
 * e valida o bloco JSON final do lead antes de dar o caso por encerrado.
 */
import { query } from "@anthropic-ai/claude-agent-sdk";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { basename, dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { createCanUseTool } from "./hitl.js";
import { createSdkHooks } from "./hooks.js";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const eml = process.argv[2] ?? "data/inbox/01-refund-request.eml";
/** Lead = triage/tools/texto; gates no código. Override: LEAD_MODEL */
const leadModel = process.env.LEAD_MODEL?.trim() || "haiku";

const OUTCOMES = ["auto_refund", "hitl_pending", "no_refund", "needs_info", "denied"] as const;
type Outcome = (typeof OUTCOMES)[number];
type LeadResult = {
  outcome: Outcome;
  order_id: string | null;
  refund_id: string | null;
  amount_cents: number | null;
  reply_drafted: boolean;
};

const prompt = readFileSync(resolve(root, "sdk/prompts/lead.md"), "utf8").replace("{{EML}}", eml);

/** Extrai e valida o último bloco ```json do lead. Retorna null se inválido. */
export function parseLeadResult(text: string): LeadResult | null {
  const blocks = [...text.matchAll(/```json\s*([\s\S]*?)```/g)];
  if (!blocks.length) return null;
  try {
    const j = JSON.parse(blocks[blocks.length - 1][1]) as Record<string, unknown>;
    if (!OUTCOMES.includes(j.outcome as Outcome)) return null;
    if (typeof j.reply_drafted !== "boolean") return null;
    return {
      outcome: j.outcome as Outcome,
      order_id: (j.order_id as string | null) ?? null,
      refund_id: (j.refund_id as string | null) ?? null,
      amount_cents: (j.amount_cents as number | null) ?? null,
      reply_drafted: j.reply_drafted,
    };
  } catch {
    return null;
  }
}

async function main() {
  console.error(`[lab] root=${root}`);
  console.error(`[lab] case=${eml}`);
  console.error(`[lab] model=${leadModel}`);

  const toolNameById = new Map<string, string>();
  const executedRefunds: Array<{ refund_id: string | null; order_id: string | null }> = [];
  let finalText = "";
  let subtype = "unknown";
  let stopReason: string | null = null;

  for await (const message of query({
    prompt,
    options: {
      cwd: root,
      model: leadModel,
      settingSources: ["project"],
      permissionMode: "default",
      maxTurns: 24,
      mcpServers: {
        ecommerce: {
          command: "node",
          args: [resolve(root, "mcp/ecommerce-server.mjs")],
        },
      },
      allowedTools: [
        "Read",
        "Bash(python .claude/skills/*/scripts/*.py)",
        "mcp__ecommerce__lookup_customer",
        "mcp__ecommerce__lookup_order",
        "mcp__ecommerce__verify_payment",
        "mcp__ecommerce__report_delivery_delay",
        "mcp__ecommerce__report_product_issue",
        "mcp__ecommerce__send_email",
        "mcp__ecommerce__process_refund",
      ],
      canUseTool: createCanUseTool(root),
      hooks: createSdkHooks(root),
    },
  })) {
    if (message.type === "assistant") {
      const content = (message as { message?: { content?: unknown } }).message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (!block || typeof block !== "object") continue;
          const b = block as { type?: string; text?: string; name?: string; id?: string; input?: unknown };
          if (b.type === "text" && b.text) console.log(b.text);
          if (b.type === "tool_use") {
            if (b.id && b.name) toolNameById.set(b.id, b.name);
            console.error(`[tool_use] id=${b.id} name=${b.name} input=${JSON.stringify(b.input)}`);
          }
        }
      }
    }
    if (message.type === "user") {
      const content = (message as { message?: { content?: unknown } }).message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (!block || typeof block !== "object") continue;
          const b = block as { type?: string; tool_use_id?: string; is_error?: boolean; content?: unknown };
          if (b.type !== "tool_result") continue;
          const body = typeof b.content === "string" ? b.content : JSON.stringify(b.content);
          console.error(`[tool_result] tool_use_id=${b.tool_use_id} is_error=${Boolean(b.is_error)} ${body?.slice(0, 500)}`);
          // Só conta refund que o servidor confirmou (sem is_error e com refund_id).
          if (toolNameById.get(b.tool_use_id ?? "")?.endsWith("process_refund") && !b.is_error) {
            const m = /"refund_id"\s*:\s*"([^"]+)"/.exec(body ?? "");
            const o = /"order_id"\s*:\s*"([^"]+)"/.exec(body ?? "");
            if (m) executedRefunds.push({ refund_id: m[1], order_id: o?.[1] ?? null });
          }
        }
      }
    }
    if (message.type === "result") {
      const r = message as { subtype?: string; result?: string; stop_reason?: string | null; num_turns?: number; is_error?: boolean };
      subtype = r.subtype ?? "unknown";
      stopReason = r.stop_reason ?? null;
      console.error(`[lab] result subtype=${subtype} stop_reason=${stopReason ?? "null"} turns=${r.num_turns ?? "?"} is_error=${r.is_error ?? false}`);
      finalText = r.result ?? finalText;
    }
  }

  // Tratamento por subtype: só "success" é um fim válido.
  const parsed = parseLeadResult(finalText);
  const problems: string[] = [];
  if (subtype !== "success") problems.push(`loop terminou com subtype=${subtype}`);
  if (!parsed) problems.push("bloco JSON final ausente ou inválido");
  if (parsed?.outcome === "auto_refund" || parsed?.refund_id) {
    const confirmed = executedRefunds.some((r) => r.refund_id === parsed?.refund_id);
    if (!confirmed) problems.push("refund_id informado sem refund confirmado pelo servidor");
  }

  const report = {
    case: basename(eml),
    at: new Date().toISOString(),
    subtype,
    stop_reason: stopReason,
    result: parsed,
    refunds_confirmed: executedRefunds,
    problems,
  };
  const outDir = resolve(root, "data/cases");
  mkdirSync(outDir, { recursive: true });
  writeFileSync(resolve(outDir, `${basename(eml)}.json`), JSON.stringify(report, null, 2) + "\n", "utf8");
  console.error(`[lab] report=data/cases/${basename(eml)}.json problems=${problems.length}`);
  if (problems.length) {
    console.error(problems.map((p) => `[lab] PROBLEM: ${p}`).join("\n"));
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
