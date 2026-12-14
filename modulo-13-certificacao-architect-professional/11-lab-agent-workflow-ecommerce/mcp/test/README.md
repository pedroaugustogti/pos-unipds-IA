# MCP tests

Separação de produção vs validação.

| Pasta | Escopo | Precisa infra? |
|-------|--------|----------------|
| `unit/` | Funções puras (labels, parsers) | Não |
| `smoke/` | Lookups EverShop + casos suporte | Postgres EverShop |
| `e2e/` | Injeta/envia e-mail, templates, pedido | Postgres + Kafka + e-mail |

## Comandos

```bash
npm run mcp:test:unit
npm run mcp:smoke
node mcp/test/e2e/send-support-templates.mjs <emailId> <template> [order]
node mcp/test/e2e/write-template-complaints.mjs
node mcp/test/e2e/place-order.mjs
```

Scripts em `mcp/scripts/` são **ops de produção** (envio real / recovery).  
Scripts em `mcp/scripts/ops/` são **destrutivos de lab** (wipe).
