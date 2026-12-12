/**
 * Model router: TriageBrief → Claude CLI (-p) → MCP ecommerce tools.
 * Usa `claude -p` (stream-json): o Agent SDK `query()` trava neste ambiente Windows.
 * Sem process_refund (HITL fora deste route).
 */
import { spawn } from "node:child_process";
import { mkdtemp, writeFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";

/**
 * @param {{ root: string, logger: object }} deps
 */
export function createAgentRouter({ root, logger }) {
  const mcpPath = resolve(root, "mcp/ecommerce-server.mjs");

  return {
    /**
     * @param {object} brief TriageBrief
     */
    async route(brief) {
      if (!process.env.ANTHROPIC_API_KEY && !process.env.CLAUDE_CODE_OAUTH_TOKEN) {
        throw new Error("ANTHROPIC_API_KEY (or CLAUDE_CODE_OAUTH_TOKEN) required for model router");
      }

      const prompt = `
Você é o router de triagem do lab Acme Commerce Support.

Recebeu este TriageBrief (JSON). Foque no campo focus (última mensagem).
Use APENAS as tools MCP ecommerce (EverShop DB) necessárias para entender e responder o caso.
IDs reais: order_number (ex. 10001 / 10002), customer_id numérico/uuid, e-mail.
NÃO chame process_refund. NÃO invente dados.

Regra crítica: suporte NUNCA inicia e-mail. Só responde inbound do cliente.
Se brief.inbound.live !== true, NÃO chame send_email (explique que falta e-mail real).

Fluxo para delivery_delay / order_inquiry de atraso:
1) lookup_order (e lookup_customer se útil)
2) report_delivery_delay com order_id e customer_note do focus
3) send_email SOMENTE se inbound.live=true:
   - to = brief.ids.fromEmail (remetente do inbound)
   - subject: Re: <brief.ids.subject>
   - body: resposta curta em pt-BR (várias linhas; sem inventar tracking)
   - email_id: ${brief.emailId}
   - in_reply_to: brief.ids.messageId

TriageBrief:
${JSON.stringify(brief, null, 2)}

Ao final, responda em texto curto com:
- intent: refund | payment_status | order_inquiry | delivery_delay | product_issue | other
- order_id / customer_id se encontrados
- o que as tools retornaram (1-3 linhas)
- resolved: yes|no (yes só se send_email foi enviado com sucesso)
`.trim();

      await logger.info({
        phase: "model_route_start",
        correlationId: brief.emailId,
        focusKind: brief.focus?.kind,
      });

      const {
        toolsCalled,
        summary,
        usage,
        turns,
        sendEmailOk,
        resolved,
      } = await runClaudePrint({
        root,
        prompt,
        mcpPath,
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
      });

      return {
        intent,
        toolsCalled,
        summary: summary.trim(),
        usage,
        turns,
        sendEmailOk,
        resolved,
      };
    },
  };
}

/**
 * MCP lê config/infra.json + config/mcp.json (cwd = lab root).
 * @param {{ root: string, prompt: string, mcpPath: string }} opts
 */
async function runClaudePrint({ root, prompt, mcpPath }) {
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

  const args = [
    "-p",
    prompt,
    "--output-format",
    "stream-json",
    "--verbose",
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
    "--permission-mode",
    "bypassPermissions",
    "--max-turns",
    "10",
  ];

  try {
    const lines = await spawnLines("claude", args, { cwd: root, timeoutMs: 180_000 });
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
    // shell:false — no Windows, shell:true concatena args e quebra o prompt/MCP.
    const child = spawn(cmd, args, {
      cwd,
      env: process.env,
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
  /** @type {Record<string, { name: string, ok: boolean }>} */
  const toolById = {};
  let summary = "";
  let usage = { input_tokens: 0, output_tokens: 0 };
  let turns = 0;

  for (const line of lines) {
    let msg;
    try {
      msg = JSON.parse(line);
    } catch {
      continue;
    }

    if (msg.type === "assistant") {
      const content = msg.message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (block?.type === "tool_use" && block.name) {
            if (String(block.name).startsWith("mcp__ecommerce__")) {
              toolsCalled.push(block.name);
              if (block.id) {
                toolById[block.id] = { name: block.name, ok: false };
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
          const denied =
            block.is_error ||
            /permission|not been granted|rejected|denied/i.test(body);
          const failed =
            /"ok"\s*:\s*false|"error"\s*:/i.test(body) &&
            !/"ok"\s*:\s*true/i.test(body);
          let ok = !denied && !failed;
          // send_email: só conta se entregue de verdade (não fallback file)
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
      turns = msg.num_turns ?? turns;
      if (msg.result) summary = summary || String(msg.result);
      const u = msg.usage || {};
      usage = {
        input_tokens: u.input_tokens ?? usage.input_tokens,
        output_tokens: u.output_tokens ?? usage.output_tokens,
      };
      if (msg.total_cost_usd != null) usage.total_cost_usd = msg.total_cost_usd;
      if (msg.is_error) {
        throw new Error(String(msg.result || "claude result error").slice(0, 400));
      }
    }
  }

  const sendEmailOk = Object.values(toolById).some(
    (t) => t.name.includes("send_email") && t.ok,
  );
  const resolvedFlag = /\bresolved\s*[:\-–]\s*\*?\*?yes\b/i.test(summary);

  return {
    toolsCalled,
    summary,
    usage,
    turns,
    sendEmailOk,
    resolved: sendEmailOk || resolvedFlag,
  };
}

function parseIntent(text) {
  const s = String(text || "");
  // só linha explícita — menções a "reembolso" no summary não sobrescrevem brief.intent
  const m = s.match(
    /(?:^|\n)\s*(?:[-*]\s*)?intent\s*[:\-–]\s*\*?\*?(refund|payment_status|order_inquiry|delivery_delay|product_issue|other)\b/i,
  );
  return m ? m[1].toLowerCase() : null;
}
