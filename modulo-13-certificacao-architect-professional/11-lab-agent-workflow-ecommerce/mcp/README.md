# MCP ecommerce (EverShop)

Servidor MCP stdio — tools:

| Tool | Uso |
|------|-----|
| `extract_email` | Parse estruturado de e-mail |
| `lookup_customer` | Cliente por id/e-mail |
| `lookup_order` | Pedido + itens + pagamentos |
| `verify_payment` | Status de pagamento |
| `process_refund` | Reembolso idempotente (HITL no host) |
| `report_delivery_delay` | Caso atraso (shipment + SLA) |
| `report_product_issue` | Caso errado/defeito/danificado/faltante |
| `send_email` | Envia resposta (From = `emailSend.from`) |

## Layout

```
mcp/
  ecommerce-server.mjs   # entry (compat .mcp.json / npm run mcp)
  src/
    index.mjs            # bootstrap
    config/load-config.mjs
    db/pool.mjs
    domain/commerce.mjs
    tools/register.mjs
  scripts/smoke.mjs
```

## Configuração (sem hardcode)

| Arquivo | Uso |
|---------|-----|
| `config/infra.json` → `postgresEvershop` | host, port, database, user, password (ou `passwordEnv`) |
| `config/mcp.json` | `server`, `paths`, `pool`, `support`, `emailSend`, `smoke` |

### `send_email`

- Provider `cloudflare`: REST `POST /accounts/{id}/email/sending/send` (token = `emailSend.tokenEnv`)
- Se o domínio não estiver em Email Sending / token sem permissão e `fallbackToFile=true` → grava em `data/outbox/`
- Habilitar live: `npx wrangler email sending enable guardiaofamilia.com.br` (token com permissão Email Sending)

O código **não** define defaults de host/porta/senha/e-mail.

## Comandos

```bash
npm run mcp
npm run mcp:smoke
npm run mcp:inspect
```
