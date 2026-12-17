/**
 * Agent SDK runner: loop multi-turn + MCP ecommerce + canUseTool (HITL) + hooks.
 * Uso: npm run case -- data/inbox/01-refund-request.eml
 *
 * Trata o resultado do loop por subtype, confere os refunds efetivamente executados
 * e valida o bloco JSON final do lead antes de dar o caso por encerrado.
 *
 * Observabilidade (fase 1): um trace_id por caso; spans por tool (phase tool.<nome>) e
 * uma linha llm.turn por resposta do modelo com uso de tokens. Logs passam pela redação
 * de lib/observability (sem corpo de tool_result, e-mail vira hash, CPF mascarado).
 */
import { query } from "@anthropic-ai/claude-agent-sdk";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { basename, dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { createCanUseTool } from "./hitl.js";
import { createSdkHooks } from "./hooks.js";
import { createLogger, type Logger } from "../../lib/observability/logger.mjs";
import { loadPricing, turnCost } from "../../lib/observability/cost.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const eml = process.argv[2] ?? "data/inbox/01-refund-request.eml";
/** Lead = triage/tools/texto; gates no código. Override: LEAD_MODEL */
const leadModel = process.env.LEAD_MODEL?.trim() || "haiku";

const pricing = loadPricing(root);

const OUTCOMES = ["auto_refund", "hitl_pending", "no_refund", "needs_info", "denied"] as const;
type Outcome = (typeof OUTCOMES)[number];
type LeadResult = {
  outcome: Outcome;
  order_id: string | null;
  refund_id: string | null;
  amount_cents: number | null;
  reply_drafted: boolean;
};

type Usage = {
  input_tokens?: number;
  output_tokens?: number;
  cache_read_input_tokens?: number;
  cache_creation_input_tokens?: number;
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

type TurnRow = Usage & { turn: number; model: string; latency_ms: number; tools: string[] };

const sumUsage = (rows: Array<Usage & { turn: number }>): Usage => ({
  input_tokens: rows.reduce((a, r) => a + (r.input_tokens ?? 0), 0),
  output_tokens: rows.reduce((a, r) => a + (r.output_tokens ?? 0), 0),
  cache_read_input_tokens: rows.reduce((a, r) => a + (r.cache_read_input_tokens ?? 0), 0),
  cache_creation_input_tokens: rows.reduce((a, r) => a + (r.cache_creation_input_tokens ?? 0), 0),
});

async function main() {
  const caseId = basename(eml);
  const logger = createLogger({
    service: "sdk-runner",
    caseId,
    auditPath: resolve(root, "data/audit/sdk-runner.jsonl"),
    echo: true,
  });
  const started = Date.now();
  logger.info("intake", { eml, model: leadModel, maxTurns: 24, root_span: logger.rootSpan });

  // Modo harness (HARNESS_DRY_RUN=1): process_refund é sempre negado; o gate só registra a decisão.
  const dryRun = process.env.HARNESS_DRY_RUN === "1";
  const gateEvents: Array<{ order_id: string; amount_cents: number; can_execute: boolean; reason_code: string }> = [];
  const toolNameById = new Map<string, string>();
  const toolSpanById = new Map<string, ReturnType<Logger["span"]>>();
  const executedRefunds: Array<{ refund_id: string | null; order_id: string | null }> = [];
  const turnRows: TurnRow[] = [];
  const turnByMessageId = new Map<string, TurnRow>();
  let lastTurnAt = Date.now();
  let finalText = "";
  let subtype = "unknown";
  let stopReason: string | null = null;
  let resultMeta: Record<string, unknown> = {};

  for await (const message of query({
    prompt,
    options: {
      cwd: root,
      model: leadModel,
      settingSources: ["project"],
      permissionMode: "dontAsk",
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
      ],
      canUseTool: createCanUseTool(root, logger, {
        dryRun,
        onGate: (e) => gateEvents.push(e),
      }),
      hooks: createSdkHooks(root, { dryRun }),
    },
  })) {
    if (message.type === "assistant") {
      const msg = (message as {
        message?: { id?: string; model?: string; usage?: Usage; content?: unknown };
      }).message;
      const now = Date.now();
      const msgId = msg?.id ?? null;
      // Uma resposta do modelo pode chegar em mais de uma mensagem (um bloco por vez): uso conta uma vez.
      let row = msgId ? turnByMessageId.get(msgId) : undefined;
      const isNew = !row;
      if (!row) {
        row = {
          turn: turnRows.length + 1,
          model: msg?.model ?? leadModel,
          input_tokens: msg?.usage?.input_tokens ?? 0,
          output_tokens: msg?.usage?.output_tokens ?? 0,
          cache_read_input_tokens: msg?.usage?.cache_read_input_tokens ?? 0,
          cache_creation_input_tokens: msg?.usage?.cache_creation_input_tokens ?? 0,
          latency_ms: now - lastTurnAt,
          tools: [],
        };
        turnRows.push(row);
        if (msgId) turnByMessageId.set(msgId, row);
      }
      lastTurnAt = now;

      const blocks = Array.isArray(msg?.content) ? (msg?.content as unknown[]) : [];
      for (const block of blocks) {
        if (!block || typeof block !== "object") continue;
        const b = block as { type?: string; text?: string; name?: string; id?: string; input?: unknown };
        if (b.type === "text" && b.text) console.log(b.text);
        if (b.type === "tool_use" && b.name) {
          if (b.id) toolNameById.set(b.id, b.name);
          const short = b.name.replace(/^mcp__ecommerce__/, "");
          row.tools.push(short);
          const span = logger.span(`tool.${short}`, { tool: short, input: b.input ?? null });
          if (b.id) toolSpanById.set(b.id, span);
        }
      }
      if (isNew) {
        const cost = turnCost(pricing, row.model, row);
        logger.info("llm.turn", {
          turn: row.turn,
          model: row.model,
          input_tokens: row.input_tokens,
          output_tokens: row.output_tokens,
          cache_read_input_tokens: row.cache_read_input_tokens,
          cache_creation_input_tokens: row.cache_creation_input_tokens,
          latency_ms: row.latency_ms,
          cost_usd: cost.cost_usd,
          price_tier: cost.tier,
          priced_model: cost.priced_model,
        });
      }
    }
    if (message.type === "user") {
      const content = (message as { message?: { content?: unknown } }).message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (!block || typeof block !== "object") continue;
          const b = block as { type?: string; tool_use_id?: string; is_error?: boolean; content?: unknown };
          if (b.type !== "tool_result") continue;
          const body = typeof b.content === "string" ? b.content : JSON.stringify(b.content) ?? "";
          // Corpo do tool_result NÃO vai para o log: só tamanho e status.
          const span = toolSpanById.get(b.tool_use_id ?? "");
          span?.end(b.is_error ? "error" : "ok", { result_bytes: body.length, is_error: Boolean(b.is_error) });
          toolSpanById.delete(b.tool_use_id ?? "");
          // Só conta refund que o servidor confirmou (sem is_error e com refund_id).
          if (toolNameById.get(b.tool_use_id ?? "")?.endsWith("process_refund") && !b.is_error) {
            const m = /"refund_id"\s*:\s*"([^"]+)"/.exec(body);
            const o = /"order_id"\s*:\s*"([^"]+)"/.exec(body);
            if (m) executedRefunds.push({ refund_id: m[1], order_id: o?.[1] ?? null });
          }
        }
      }
    }
    if (message.type === "result") {
      const r = message as unknown as {
        subtype?: string;
        result?: string;
        stop_reason?: string | null;
        num_turns?: number;
        is_error?: boolean;
        duration_ms?: number;
        duration_api_ms?: number;
        total_cost_usd?: number;
        usage?: Usage;
        modelUsage?: Record<string, unknown>;
      };
      subtype = r.subtype ?? "unknown";
      stopReason = r.stop_reason ?? null;
      finalText = r.result ?? finalText;
      resultMeta = {
        subtype,
        stop_reason: stopReason,
        num_turns: r.num_turns ?? null,
        is_error: r.is_error ?? false,
        duration_ms: r.duration_ms ?? null,
        duration_api_ms: r.duration_api_ms ?? null,
        total_cost_usd: r.total_cost_usd ?? null,
        usage: r.usage ?? null,
        model_usage: r.modelUsage ?? null,
      };
      logger.info("llm.case", resultMeta);
    }
  }

  // Tratamento por subtype: só "success" é um fim válido.
  const parsed = parseLeadResult(finalText);
  const problems: string[] = [];
  if (subtype !== "success") problems.push(`loop terminou com subtype=${subtype}`);
  if (!parsed) problems.push("bloco JSON final ausente ou inválido");
  // Em dry-run nenhum refund é executado: a checagem de refund confirmado não se aplica.
  if (!dryRun && (parsed?.outcome === "auto_refund" || parsed?.refund_id)) {
    const confirmed = executedRefunds.some((r) => r.refund_id === parsed?.refund_id);
    if (!confirmed) problems.push("refund_id informado sem refund confirmado pelo servidor");
  }

  const totals = sumUsage(turnRows);
  const report = {
    case: caseId,
    at: new Date().toISOString(),
    trace_id: logger.traceId,
    subtype,
    stop_reason: stopReason,
    result: parsed,
    refunds_confirmed: executedRefunds,
    dry_run: dryRun,
    refund_attempts: gateEvents.length,
    refunds_would_execute: gateEvents.filter((e) => e.can_execute),
    problems,
    metrics: {
      duration_ms: Date.now() - started,
      turns: turnRows.length,
      usage: totals,
      turn_usage: turnRows,
      sdk: resultMeta,
    },
  };
  const outDir = resolve(root, "data/cases");
  mkdirSync(outDir, { recursive: true });
  writeFileSync(resolve(outDir, `${caseId}.json`), JSON.stringify(report, null, 2) + "\n", "utf8");
  logger.info("case_end", {
    status: problems.length ? "error" : "ok",
    outcome: parsed?.outcome ?? null,
    problems: problems.length,
    report: `data/cases/${caseId}.json`,
    duration_ms: Date.now() - started,
  });
  if (problems.length) {
    for (const p of problems) logger.error("case_problem", { problem: p });
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
