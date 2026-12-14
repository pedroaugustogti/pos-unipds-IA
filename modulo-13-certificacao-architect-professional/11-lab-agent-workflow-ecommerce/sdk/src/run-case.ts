/**
 * Agent SDK runner — loop multi-turn + MCP ecommerce + canUseTool HITL + hooks.
 * Uso: npm run case -- data/inbox/01-refund-request.eml
 */
import { query } from "@anthropic-ai/claude-agent-sdk";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { createCanUseTool } from "./hitl.js";
import { createSdkHooks } from "./hooks.js";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const eml = process.argv[2] ?? "data/inbox/01-refund-request.eml";
/** Lead = triage/tools/texto; gates no código. Override: LEAD_MODEL */
const leadModel = process.env.LEAD_MODEL?.trim() || "haiku";

const prompt = `
Você é o lead do lab Acme Commerce Support.

Processe o e-mail: ${eml}

Fluxo obrigatório:
1) Skill/procedimento email-intake (python .claude/skills/email-intake/scripts/parse_email.py)
2) lookup_customer e/ou lookup_order + verify_payment via MCP ecommerce
   — passe SEMPRE claimant_email = From do .eml em lookup_order/verify_payment/report_*/process_refund
   — se ownership_mismatch: NÃO mutar pedido; peça e-mail da compra
3) Se refund: avalie política (python .claude/skills/hitl-refund-gate/scripts/eval_policy.py ...)
4) process_refund só se elegível + ownership ok; high-value depende de HITL (canUseTool)
5) Redija resposta ao cliente (compose-reply)
Não invente dados — use tools/MCP.
`.trim();

async function main() {
  console.error(`[lab] root=${root}`);
  console.error(`[lab] case=${eml}`);
  console.error(`[lab] model=${leadModel}`);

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
        "Bash(python *)",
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
    // Stream do Agent SDK: assistant (text|tool_use) → runtime executa tool →
    // user (tool_result) → novo turn. Roteamento MCP = mcpServers + nome mcp__server__tool.
    if (message.type === "assistant") {
      const content = (message as { message?: { content?: unknown } }).message?.content;
      if (Array.isArray(content)) {
        for (const block of content) {
          if (!block || typeof block !== "object") continue;
          const b = block as { type?: string; text?: string; name?: string; id?: string; input?: unknown };
          if (b.type === "text" && b.text) console.log(b.text);
          if (b.type === "tool_use") {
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
          const b = block as {
            type?: string;
            tool_use_id?: string;
            is_error?: boolean;
            content?: unknown;
          };
          if (b.type === "tool_result") {
            const body =
              typeof b.content === "string" ? b.content : JSON.stringify(b.content);
            console.error(
              `[tool_result] tool_use_id=${b.tool_use_id} is_error=${Boolean(b.is_error)} ${body?.slice(0, 500)}`,
            );
          }
        }
      }
    }
    if (message.type === "result") {
      const r = message as {
        subtype?: string;
        result?: string;
        stop_reason?: string | null;
        num_turns?: number;
        is_error?: boolean;
      };
      console.error(
        `[lab] result subtype=${r.subtype ?? "?"} stop_reason=${r.stop_reason ?? "null"} turns=${r.num_turns ?? "?"} is_error=${r.is_error ?? false}`,
      );
      if (r.result) console.log(r.result);
    }
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
