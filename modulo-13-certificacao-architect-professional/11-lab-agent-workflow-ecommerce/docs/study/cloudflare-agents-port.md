# Port map — Lab HITL/MCP → Cloudflare Agents SDK

Study note (CCAR-P D3/D5): same ecommerce refund workflow, Cloudflare-native runtime.

## Lab today → Cloudflare product

| Lab piece | Cloudflare | Why |
|-----------|------------|-----|
| Lead + subagents (Claude Code) | Agents SDK `Agent` / chat agent | Stateful agent on Durable Object |
| `.mcp.json` + `mcp/ecommerce-server.mjs` (stdio) | Worker + `createMcpHandler` | Remote MCP over HTTP; same tools |
| `policy/hitl-refund.yaml` + approval file | `AgentWorkflow` + `waitForApproval()` | Durable pause up to days; no FS gate |
| PreToolUse `pre_refund_gate.mjs` | Workflow step before `process_refund` | Gate in code, not prompt |
| `sdk/src/hitl.ts` canUseTool | Workflow approval payload | Same bind-to-args idea |
| `data/audit/*.jsonl` | Workflow logs + Workers observability | Centralized audit |

## HITL rule (unchanged)

`amount_cents <= 10000` → auto refund. Above → **pre-execution** approval (`finance_ops`), bind to `sha256(tool+args)`, timeout reject.

Cloudflare pattern that matches: **Workflow-based approval** (`waitForApproval`), not “trust the model”.

## Sketch — durable refund workflow

```ts
import { Agent } from "agents";
import { AgentWorkflow } from "agents/workflows";
import type { AgentWorkflowEvent, AgentWorkflowStep } from "agents/workflows";

const AUTO_MAX_CENTS = 10_000;

type RefundParams = {
  order_id: string;
  customer_id: string;
  amount_cents: number;
  reason_id: string;
  payment_id: string;
  idempotency_key: string;
};

export class RefundWorkflow extends AgentWorkflow<RefundAgent, RefundParams> {
  async run(event: AgentWorkflowEvent<RefundParams>, step: AgentWorkflowStep) {
    const refund = event.payload;

    await step.do("verify_payment", async () => {
      // call MCP tool verify_payment / lookup_order
      return { ok: true };
    });

    if (refund.amount_cents > AUTO_MAX_CENTS) {
      await this.reportProgress({
        step: "hitl_refund",
        status: "pending",
        message: `Awaiting finance_ops for ${refund.order_id} (${refund.amount_cents} BRL cents)`,
      });

      await this.waitForApproval(step, { timeout: "15 minutes" });
      // on timeout: reject_and_notify (lab policy timeout_s: 900)
    }

    return step.do("process_refund", async () => {
      // MCP process_refund with idempotency_key
      return { status: "refunded", order_id: refund.order_id };
    });
  }
}

export class RefundAgent extends Agent<Env> {
  // schedule / queue RefundWorkflow per inbox case
}
```

## Sketch — host lab tools as remote MCP

Replace stdio transport with Worker HTTP MCP (same tool names as `ecommerce-server.mjs`):

```ts
import { McpServer } from "@modelcontextprotocol/server";
import { createMcpHandler } from "agents/mcp/server";
import { z } from "zod";

function createEcommerceServer() {
  const server = new McpServer({ name: "acme-ecommerce", version: "1.0.0" });

  server.registerTool(
    "process_refund",
    {
      description: "Idempotent refund; high-value must be gated by RefundWorkflow",
      inputSchema: z.object({
        order_id: z.string(),
        amount_cents: z.number().int(),
        reason_id: z.string(),
        idempotency_key: z.string(),
      }),
    },
    async (args) => {
      // same store/audit logic as mcp/ecommerce-server.mjs
      return {
        content: [{ type: "text", text: JSON.stringify({ ok: true, ...args }) }],
      };
    },
  );

  // also: lookup_customer, lookup_order, verify_payment
  return server;
}

export default {
  fetch: createMcpHandler(createEcommerceServer),
};
```

## Skills to load when implementing

- `agents-sdk` — Agent, MCP, HITL
- `durable-objects` — agent state / coordination per case
- `workers-best-practices` + `wrangler` — deploy
- `cloudflare-email-service` — real inbox instead of `.eml` fixtures

## Takeaway for the exam

D5 stays: **policy in code + durable gate before money movement**. Cloudflare upgrades the lab’s file-based HITL into Workflows that survive process restarts; D3 upgrades stdio MCP into a securable remote MCP Worker.
