# MCP server com least-privilege (allowlist de tools)

> Skills **3.1** e **3.2** · Fontes: [MCP — Tools](https://modelcontextprotocol.io/specification/2025-06-18/server/tools) · [MCP TypeScript SDK](https://github.com/modelcontextprotocol/typescript-sdk) · [Claude Code — MCP](https://docs.anthropic.com/en/docs/claude-code/mcp) · [Claude Code — IAM](https://docs.anthropic.com/en/docs/claude-code/iam)

## Cenário corporativo

Banco digital: agente de atendimento precisa consultar clientes e transações e solicitar reembolsos. O servidor MCP interno originalmente expunha `run_sql` e `bash` com role admin. Meta: expor **apenas** operações de negócio, parametrizadas, com credencial **read-only** (exceto `issue_refund`, escopo estreito), saída paginada e PII mascarada.

| Antes | Depois |
|-------|--------|
| `run_sql(query: string)` | `get_customer_summary(id)`, `list_transactions(id, since, limit≤50)` |
| `bash(cmd)` | **removido** |
| `send_email(to, body)` | `send_status_email(customer_id, template_id)` (destino = e-mail cadastrado) |
| `issue_refund(any)` | `issue_refund(order_id, amount ≤ teto, idempotency_key)` |
| credencial `db_admin` | `db_readonly` + `payments_refund_scope` |

## 1. Servidor MCP (TypeScript)

```ts
// server.ts
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { z } from "zod";

const ALLOWED_TOOLS = new Set(
  (process.env.MCP_ALLOWED_TOOLS ?? "get_customer_summary,list_transactions").split(","),
);
const MAX_REFUND_CENTS = 50_000;

const server = new McpServer({ name: "bank-support", version: "1.2.0" });

// Registra só o que está na allowlist (deploy-time). Tool não registrada não existe p/ o modelo.
function guarded<T extends z.ZodRawShape>(
  name: string,
  description: string,
  shape: T,
  handler: (args: z.infer<z.ZodObject<T>>) => Promise<string>,
) {
  if (!ALLOWED_TOOLS.has(name)) return;
  server.tool(name, description, shape, async (args) => ({
    content: [{ type: "text", text: await handler(args as never) }],
  }));
}

guarded(
  "get_customer_summary",
  "Resumo do cliente (nome, plano, status). PII mascarada. Use antes de list_transactions.",
  { customer_id: z.string().regex(/^cus_[a-z0-9]{10,}$/) },
  async ({ customer_id }) => JSON.stringify(maskPII(await db.ro.customerSummary(customer_id))),
);

guarded(
  "list_transactions",
  "Lista transações do cliente, mais recentes primeiro. Paginado (limit ≤ 50).",
  {
    customer_id: z.string().regex(/^cus_[a-z0-9]{10,}$/),
    since: z.string().date().optional(),
    limit: z.number().int().min(1).max(50).default(20),
    cursor: z.string().optional(),
  },
  async (a) => JSON.stringify(await db.ro.listTransactions(a)), // query parametrizada, role read-only
);

guarded(
  "issue_refund",
  "Reembolso de um pedido. Exige idempotency_key estável por intenção. Acima do teto exige aprovação humana.",
  {
    order_id: z.string(),
    amount_cents: z.number().int().positive().max(MAX_REFUND_CENTS),
    idempotency_key: z.string().min(16),
  },
  async (a) => JSON.stringify(await payments.refund(a, { idempotencyKey: a.idempotency_key })),
);

await server.connect(new StdioServerTransport());
```

## 2. Camadas de enforcement no cliente (Claude Code)

`.mcp.json` (sem segredo em texto claro):

```json
{
  "mcpServers": {
    "bank-support": {
      "command": "node",
      "args": ["dist/server.js"],
      "env": {
        "MCP_ALLOWED_TOOLS": "get_customer_summary,list_transactions",
        "DB_URL": "${BANK_RO_DB_URL}"
      }
    }
  }
}
```

`.claude/settings.json` — allow/deny no host (aplicado pelo harness, não pelo modelo):

```json
{
  "permissions": {
    "allow": [
      "mcp__bank-support__get_customer_summary",
      "mcp__bank-support__list_transactions"
    ],
    "ask": ["mcp__bank-support__issue_refund"],
    "deny": ["Bash", "WebFetch"]
  }
}
```

Subagente de leitura (`.claude/agents/support-reader.md`):

```yaml
---
name: support-reader
description: Consulta clientes e transações. Somente leitura. Use para triagem.
tools: mcp__bank-support__get_customer_summary, mcp__bank-support__list_transactions
---
```

## 3. Hook `PreToolUse` — validação determinística

```ts
// hooks/pre-tool-use.ts — lê JSON do stdin; exit 2 bloqueia e devolve motivo ao modelo
const input = JSON.parse(await Bun.stdin.text());
if (input.tool_name === "mcp__bank-support__issue_refund") {
  const { amount_cents } = input.tool_input;
  if (amount_cents > 10_000) {
    console.error("Reembolso > R$100 requer aprovação humana (ticket de aprovação).");
    process.exit(2);
  }
}
```

## Camadas (defesa em profundidade)

| # | Camada | Controle |
|---|--------|----------|
| 1 | Registro do servidor | Só tools da allowlist existem |
| 2 | Schema (zod) | Tipos, regex de ID, `limit ≤ 50`, teto de valor |
| 3 | Host (permissions) | `allow` / `ask` / `deny` |
| 4 | Hook | Regras de negócio determinísticas |
| 5 | Credencial | `db_readonly`; scope de refund; RLS por tenant |
| 6 | Saída | PII mascarada, paginação |
| 7 | Audit | Log com `user_id`, `agent_id`, `tool`, resultado (redigido) |

## Armadilhas

- Confiar só no `description` ("não use para…") — não enforce.
- Manter `db_admin` "porque a tool valida" — qualquer bypass vira admin.
- Esquecer `tools:` no subagente → herda tudo.
- Versionar `.mcp.json` com token.

## Ver também

- [3.1](../conteudo/31-least-privilege-tools.md) · [3.2](../conteudo/32-authn-authz.md) · [idempotency-payments.md](./idempotency-payments.md)
