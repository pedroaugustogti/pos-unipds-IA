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
| `redact_pii` | Máscara e-mail/CPF/telefone/cartão (drafts/logs) |
| `send_email` | Templates HTML + reply (suporte) / outbound (`purchase-confirmation`) |

## Layout

```
mcp/
  ecommerce-server.mjs          # entry (npm run mcp / .mcp.json)
  src/                          # código de produção
    index.mjs                   # bootstrap
    config/                     # load-config
    db/                         # pool EverShop
    domain/                     # orders, support-cases, email-dispatch, purchase-confirmation, money
    adapters/email/             # wrangler | cloudflare | file
    lib/                        # mcp-response/audit + email-* helpers
    tools/                      # 1 arquivo por tool + register.mjs
  scripts/                      # CLIs de ops (produção)
    send-purchase-from-order.mjs
    resend-live-reply.mjs
    ops/                        # lab destrutivo
      wipe-lab-state.mjs
  test/                         # validação (não é runtime)
    unit/
    smoke/
    e2e/
```

## Configuração (sem hardcode)

| Arquivo | Uso |
|---------|-----|
| `config/infra.json` → `postgresEvershop` | host, port, database, user, `passwordEnv` → `.env` |
| `config/mcp.json` | `server`, `pool`, `support`, `emailSend` |
| `config/test/smoke.json` | Fixtures smoke/e2e (`email`, `orderId`) |
| `ecommerce_obs.process_events` | Audit MCP / pipeline |
| `ecommerce_inbox.email_send_idempotency` | Idempotência de envio |

### `send_email`

- Templates: `templates/email/html/{purchase-confirmation,support-refund,support-delivery,support-payment}.html`
- Suporte (`support-*`): reply-only — exige `email_id` de inbound live (Gmail→Routing); subject/thread do inbound
- Labels PT-BR: `src/lib/email-labels.mjs` (aplicado no dispatch de templates)
- Checkout (`purchase-confirmation`): outbound — EverShop `order_placed` ou `npm run mcp:send-purchase -- <order>`
- Provider `cloudflare` / `wrangler` / `file`; `fallbackToFile=true` → tmp OS (não `data/`)

O código **não** define defaults de host/porta/senha/e-mail.

## Comandos

```bash
npm run mcp
npm run mcp:inspect
npm run mcp:smoke
npm run mcp:test:unit
npm run mcp:send-purchase -- 10001
npm run mcp:ops:wipe          # destrutivo — lab only
```

Detalhes de teste: [`test/README.md`](./test/README.md).
