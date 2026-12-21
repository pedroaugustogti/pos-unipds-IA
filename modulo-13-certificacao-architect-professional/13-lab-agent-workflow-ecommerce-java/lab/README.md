# Lab 13 — dados, config e infra local

Tudo que o runtime Java lê no filesystem fica sob **`lab/`** (ou `ACME_NODE_LAB_ROOT`).

## Layout

| Pasta / arquivo | Uso |
|-----------------|-----|
| `config/` | `models.json`, `router.json`, `inbox-poll.json`, harness |
| `policy/` | HITL refund |
| `templates/email/` | MCP `send_email` |
| `data/` | inbox `.eml`, casos, audit, model-reliability |
| `db/` | SQL init + `apply-full.ps1` |
| `docker-compose.yml` | Postgres inbox + Kafka |
| `.env` | Secrets locais (copiar de `.env.example`, gitignored) |

## Infra

```powershell
cd lab
copy .env.example .env   # preencher ANTHROPIC_API_KEY
docker compose up -d
.\db\apply-full.ps1      # se o volume já existia sem init
```

Na raiz do reactor:

```powershell
.\scripts\sync-local-secrets-from-env.ps1   # lab/.env → local/application-secrets.yml
```

**EverShop** (JDBC `:5441` no MCP): continua no módulo **12-lab-ecommerce-evershop** — não faz parte deste compose.