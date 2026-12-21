# Config

## Runtime

| Arquivo | Função |
|---------|--------|
| `mcp.json` | Servidor MCP, pool, support SLA, emailSend |
| `infra.json` | Postgres (inbox/obs/evershop via `passwordEnv`), Kafka — senhas só no `.env` |
| `models.json` | Pin Haiku (lead/router/subagents) + env overrides |
| `model-reliability.json` | Dimensões + limiares de upgrade (ver `docs/MODEL-RELIABILITY.md`) |
| `inbox-poll.json` | Cloudflare Email Routing / KV / poll |
| `router.json` | Model router (Haiku/Sonnet) no consume |

Audit MCP → `ecommerce_obs.process_events`.  
Idempotência de e-mail → `ecommerce_inbox.email_send_idempotency`.

## Teste (`test/`)

| Arquivo | Função |
|---------|--------|
| `test/smoke.json` | Fixtures `mcp:smoke` / `place-order` |
| `test/e2e.json` | Casos inbox e2e |
