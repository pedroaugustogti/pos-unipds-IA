/**
 * Model router: TriageBrief → Claude CLI (-p) → MCP ecommerce tools.
 * Otimizado p/ custo: --bare + model haiku + brief compacto + maxTurns baixo.
 */
import { spawn } from "node:child_process";
import { mkdtemp, writeFile, rm, readFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";

const DEFAULT_ROUTER = {
  model: "haiku",
  maxTurns: 5,
  bare: true,
  compactBrief: true,
  noSessionPersistence: true,
  timeoutMs: 120_000,
};

/**
 * @param {{ root: string, logger: object, routerConfig?: object }} deps
 */
export function createAgentRouter({ root, logger, routerConfig = {} }) {
  const mcpPath = resolve(root, "mcp/ecommerce-server.mjs");
  const cfg = { ...DEFAULT_ROUTER, ...routerConfig };

  return {
    /**
     * @param {object} brief TriageBrief
     */
    async route(brief) {
      const model = process.env.ROUTER_MODEL || cfg.model || "haiku";
      const maxTurns = Number(process.env.ROUTER_MAX_TURNS || cfg.maxTurns || 5);
      const payload = cfg.compactBrief ? compactBrief(brief) : brief;

      const systemPrompt = [
        "Router de triagem Acme Commerce Support.",
        "OBRIGATÓRIO: chame tools MCP agora. NÃO descreva o plano — execute. NÃO peça confirmação.",
        "Use só tools MCP ecommerce. IDs reais (order_number/customer). NÃO invente. NÃO chame process_refund.",
        "OWNERSHIP: em lookup_order, verify_payment, report_delivery_delay, report_product_issue passe SEMPRE claimant_email=brief.ids.fromEmail (From do inbound). Se ownership_mismatch: NÃO abra caso; send_email pedindo e-mail da compra / comprovante.",
        "Suporte NUNCA inicia e-mail: send_email só se inbound.live=true (passe email_id do brief).",
        "send_email: template=support-delivery|support-refund|support-payment + email_id. Sem purchase-confirmation no suporte.",
        "support-refund template_vars OBRIGATÓRIOS: order_number, customer_name, refund_status, refund_amount, refund_reason, case_id (do report_product_issue), support_message. Nunca envie support-refund com esses campos vazios.",
        "PII: antes de support_message/drafts ao cliente, chame redact_pii (mode=mask). Nunca espelhe CPF/e-mail/telefone completos no corpo.",
        "delivery_delay: lookup_order(claimant_email) → report_delivery_delay(claimant_email) → send_email support-delivery.",
        "refund: lookup_order(claimant_email) → lookup_customer → send_email support-refund com vars completas (sem process_refund).",
        "payment_status: lookup_order(claimant_email) → verify_payment(claimant_email) → send_email support-payment.",
        "product_issue/wrong_item/damaged: lookup_order(claimant_email) → report_product_issue(claimant_email) → send_email support-refund com case_id/refund_*.",
        "Resposta final curta: intent, order_id, customer_id, ownership ok|mismatch, 1-3 linhas das tools, resolved: yes|no.",
      ].join(" ");

      const prompt = `TriageBrief:\n${JSON.stringify(payload)}\n\nExecute o fluxo mínimo e responda no formato pedido.`;

      const bare = cfg.bare !== false;
      if (bare && !resolveApiKey()) {
        throw new Error(
          "router bare=true sem ANTHROPIC_API_KEY — login Cursor/CLI não autentica --bare",
        );
      }

      await logger.info({
        phase: "model_route_start",
        correlationId: brief.emailId,
        focusKind: brief.focus?.kind,
        model,
        maxTurns,
        bare,
        compactBrief: Boolean(cfg.compactBrief),
        auth: resolveApiKey() ? "api_key" : "oauth_or_login",
      });

      const {
        toolsCalled,
        tools,
        summary,
        usage,
        turns,
        sendEmailOk,
        resolved,
        diagnostics,
      } = await runClaudePrint({
        root,
        prompt,
        systemPrompt,
        mcpPath,
        model,
        maxTurns,
        bare,
        noSessionPersistence: cfg.noSessionPersistence !== false,
        timeoutMs: Number(cfg.timeoutMs || 120_000),
      });

      const intent = parseIntent(summary) || brief.intent || null;

      await logger.info({
        phase: "model_route_done",
        correlationId: brief.emailId,
        intent,
        toolsCalled,
        usage,
        turns,
        sendEmailOk,
        resolved,
        model,
        // resultSeen=false com streamLines=0 indica falha antes do result (auth/timeout), não ausência de tools.
        result_seen: diagnostics?.resultSeen ?? null,
        stream_lines: diagnostics?.streamLines ?? null,
      });

      return {
        intent,
        toolsCalled,
        tools,
        summary: summary.trim(),
        usage,
        turns,
        sendEmailOk,
        resolved,
        model,
      };
    },
  };
}

/** @param {string} root */
export async function loadRouterConfig(root) {
  try {
    const raw = await readFile(join(root, "config", "router.json"), "utf8");
    const j = JSON.parse(raw);
    const { comment, $schema, ...rest } = j;
    return rest;
  } catch {
    return {};
  }
}

/**
 * Corta tokens: sem historyPoints longos / campos irrelevantes.
 * @param {object} brief
 */
function compactBrief(brief) {
  return {
    emailId: brief.emailId,
    intent: brief.intent,
    focus: {
      kind: brief.focus?.kind,
      preview: String(brief.focus?.preview || "").slice(0, 400),
    },
    ids: {
      orderId: brief.ids?.orderId ?? null,
      customerId: brief.ids?.customerId ?? null,
      fromEmail: brief.ids?.fromEmail ?? null,
      messageId: brief.ids?.messageId ?? null,
      subject: brief.ids?.subject ?? null,
    },
    inbound: brief.inbound
      ? {
          live: Boolean(brief.inbound.live),
          synthetic: Boolean(brief.inbound.synthetic),
        }
      : undefined,
  };
}

/**
 * @param {{
 *   root: string,
 *   prompt: string,
 *   systemPrompt: string,
 *   mcpPath: string,
 *   model: string,
 *   maxTurns: number,
 *   bare: boolean,
 *   noSessionPersistence: boolean,
 *   timeoutMs: number,
 * }} opts
 */
async function runClaudePrint({
  root,
  prompt,
  systemPrompt,
  mcpPath,
  model,
  maxTurns,
  bare,
  noSessionPersistence,
  timeoutMs,
}) {
  const dir = await mkdtemp(join(tmpdir(), "inbox-router-"));
  const mcpConfigPath = join(dir, "mcp.json");
  await writeFile(
    mcpConfigPath,
    JSON.stringify({
      mcpServers: {
        ecommerce: {
          command: "node",
          args: [mcpPath],
        },
      },
    }),
    "utf8",
  );

  /** @type {string[]} */
  const args = [];
  if (bare) args.push("--bare");
  args.push(
    "-p",
    prompt,
    "--system-prompt",
    systemPrompt,
    "--output-format",
    "stream-json",
    "--verbose",
    "--model",
    model,
    "--mcp-config",
    mcpConfigPath,
    "--allowedTools",
    [
      "mcp__ecommerce__lookup_customer",
      "mcp__ecommerce__lookup_order",
      "mcp__ecommerce__verify_payment",
      "mcp__ecommerce__report_delivery_delay",
      "mcp__ecommerce__report_product_issue",
      "mcp__ecommerce__send_email",
    ].join(","),
    // dontAsk: tool fora de --allowedTools é negada, sem prompt. bypassPermissions removido.
    "--permission-mode",
    "dontAsk",
    // Refund nunca pelo router: a aprovação HITL não passa por aqui.
    "--disallowedTools",
    "mcp__ecommerce__process_refund",
    "--max-turns",
    String(maxTurns),
  );
  if (noSessionPersistence) args.push("--no-session-persistence");

  try {
    const lines = await spawnLines("claude", args, { cwd: root, timeoutMs });
    return parseStreamJson(lines);
  } finally {
    await rm(dir, { recursive: true, force: true }).catch(() => undefined);
  }
}

/**
 * @param {string} cmd
 * @param {string[]} args
 * @param {{ cwd: string, timeoutMs: number }} opts
 */
function spawnLines(cmd, args, { cwd, timeoutMs }) {
  return new Promise((resolvePromise, reject) => {
    // Windows: shell:true concatena argv sem escapar → -p / --system-prompt
    // quebram no 1º espaço (Claude só vê "TriageBrief"). shell:false + .exe no PATH.
    const child = spawn(cmd, args, {
      cwd,
      env: childEnv(),
      shell: false,
      windowsHide: true,
      stdio: ["ignore", "pipe", "pipe"],
    });

    let stdout = "";
    let stderr = "";
    const timer = setTimeout(() => {
      child.kill();
      reject(new Error(`claude -p timed out after ${timeoutMs}ms`));
    }, timeoutMs);

    child.stdout.setEncoding("utf8");
    child.stderr.setEncoding("utf8");
    child.stdout.on("data", (chunk) => {
      stdout += chunk;
    });
    child.stderr.on("data", (chunk) => {
      stderr += chunk;
    });
    child.on("error", (err) => {
      clearTimeout(timer);
      reject(err);
    });
    child.on("close", (code) => {
      clearTimeout(timer);
      const combined = `${stdout}\n${stderr}`;
      if (/Not logged in|Please run \/login/i.test(combined)) {
        reject(
          new Error(
            "claude CLI sem sessão: defina ANTHROPIC_API_KEY no .env (router --bare ignora /login)",
          ),
        );
        return;
      }
      if (code !== 0 && !stdout.includes('"type":"result"')) {
        reject(
          new Error(
            `claude -p exited ${code}: ${(stderr || stdout).slice(0, 400)}`,
          ),
        );
        return;
      }
      resolvePromise(stdout.split(/\r?\n/).filter(Boolean));
    });
  });
}

/**
 * @param {string[]} lines
 */
function parseStreamJson(lines) {
  const toolsCalled = [];
  /** @type {Record<string, { name: string, ok: boolean, input: unknown, result: string }>} */
  const toolById = {};
  let summary = "";
  let usage = { input_tokens: 0, output_tokens: 0 };
  let turns = 0;
  // Uso por resposta do modelo (mensagens "assistant"); a mesma resposta pode vir em mais de um bloco.
  const seenMessageIds = new Set();
  let assistantTurns = 0;
  let assistantInput = 0;
  let assistantOutput = 0;
  let assistantCacheRead = 0;
  let assistantCacheCreate = 0;
  let resultSeen = false;

  for (const line of lines) {
    let msg;
    try {
      msg = JSON.parse(line);
    } catch {
      continue;
    }

    if (msg.type === "assistant") {
      const mid = msg.message?.id;
      const mu = msg.message?.usage;
      if (mu && (!mid || !seenMessageIds.has(mid))) {
        if (mid) seenMessageIds.add(mid);
        assistantTurns += 1;
        assistantInput += Number(mu.input_tokens ?? 0);
        assistantOutput += Number(mu.output_tokens ?? 0);
        assistantCacheRead += Number(mu.cache_read_input_tokens ?? 0);
        assistantCacheCreate += Number(mu.cache_creation_input_tokens ?? 0);
      }
      const content = msg.message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (block?.type === "tool_use" && block.name) {
            if (String(block.name).startsWith("mcp__ecommerce__")) {
              toolsCalled.push(block.name);
              if (block.id) {
                toolById[block.id] = {
                  name: block.name,
                  ok: false,
                  input: block.input ?? null,
                  result: "",
                };
              }
            }
          }
          if (block?.type === "text" && block.text) {
            summary += (summary ? "\n" : "") + block.text;
          }
        }
      }
    }

    if (msg.type === "user") {
      const content = msg.message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (block?.type !== "tool_result" || !block.tool_use_id) continue;
          const entry = toolById[block.tool_use_id];
          if (!entry) continue;
          const body =
            typeof block.content === "string"
              ? block.content
              : JSON.stringify(block.content ?? "");
          entry.result = body.slice(0, 4000);
          const denied =
            block.is_error ||
            /permission|not been granted|rejected|denied/i.test(body);
          const failed =
            /"ok"\s*:\s*false|"error"\s*:/i.test(body) &&
            !/"ok"\s*:\s*true/i.test(body);
          let ok = !denied && !failed;
          if (entry.name.includes("send_email")) {
            ok =
              ok &&
              /"status"\s*:\s*"sent"/i.test(body) &&
              !/"status"\s*:\s*"queued_local"/i.test(body);
          }
          entry.ok = ok;
        }
      }
    }

    if (msg.type === "result") {
      resultSeen = true;
      turns = msg.num_turns ?? turns;
      if (msg.result) summary = summary || String(msg.result);
      // Totais do result (CLI): usage + modelUsage (camelCase). Fallback: soma por turn.
      const u = msg.usage || {};
      const modelUsage = msg.modelUsage || msg.model_usage_since_last_result || {};
      let input = Number(u.input_tokens ?? 0);
      let output = Number(u.output_tokens ?? 0);
      let cacheRead = Number(u.cache_read_input_tokens ?? 0);
      let cacheCreate = Number(u.cache_creation_input_tokens ?? 0);
      if (!input && !output) {
        for (const m of Object.values(modelUsage)) {
          if (!m || typeof m !== "object") continue;
          input += Number(m.inputTokens ?? 0);
          output += Number(m.outputTokens ?? 0);
          cacheRead += Number(m.cacheReadInputTokens ?? 0);
          cacheCreate += Number(m.cacheCreationInputTokens ?? 0);
        }
      }
      if (!input && !output) {
        input = assistantInput;
        output = assistantOutput;
        cacheRead = assistantCacheRead;
        cacheCreate = assistantCacheCreate;
      }
      usage = {
        input_tokens: input,
        output_tokens: output,
        cache_read_input_tokens: cacheRead,
        cache_creation_input_tokens: cacheCreate,
      };
      if (msg.total_cost_usd != null) usage.total_cost_usd = Number(msg.total_cost_usd);
      else {
        const cost = Object.values(modelUsage).reduce((acc, m) => acc + Number(m?.costUSD ?? 0), 0);
        if (cost) usage.total_cost_usd = cost;
      }
      if (msg.is_error) {
        throw new Error(String(msg.result || "claude result error").slice(0, 400));
      }
    }
  }

  const tools = Object.values(toolById).map((t) => ({
    name: String(t.name).replace(/^mcp__ecommerce__/, ""),
    ok: t.ok,
    input: t.input,
    result: t.result,
  }));
  const sendEmailOk = tools.some((t) => t.name === "send_email" && t.ok);
  const resolvedFlag = /\bresolved\s*[:\-–]\s*\*?\*?yes\b/i.test(summary);

  return {
    toolsCalled,
    tools,
    summary,
    usage,
    turns: turns || assistantTurns,
    sendEmailOk,
    resolved: sendEmailOk || resolvedFlag,
    diagnostics: { streamLines: lines.length, resultSeen, assistantTurns },
  };
}

function parseIntent(text) {
  const s = String(text || "");
  const m = s.match(
    /(?:^|\n)\s*(?:[-*]\s*)?intent\s*[:\-–]\s*\*?\*?(refund|payment_status|order_inquiry|delivery_delay|product_issue|other)\b/i,
  );
  return m ? m[1].toLowerCase() : null;
}

/**
 * Chave da API: LAB_ANTHROPIC_KEY tem prioridade; cai em ANTHROPIC_API_KEY.
 * Nunca logar o valor.
 */
function resolveApiKey() {
  return (process.env.LAB_ANTHROPIC_KEY || "").trim() || (process.env.ANTHROPIC_API_KEY || "").trim();
}

/** Env do processo filho `claude`: repassa a chave resolvida como ANTHROPIC_API_KEY. */
function childEnv() {
  const key = resolveApiKey();
  return key ? { ...process.env, ANTHROPIC_API_KEY: key } : { ...process.env };
}
