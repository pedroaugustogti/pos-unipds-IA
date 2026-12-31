# Secrets locais (gitignored)

| Arquivo | Commit? |
|---------|---------|
| `application-secrets.yml.example` | Sim (sem valores) |
| `.env.example` | Sim |
| `application-secrets.yml`, `.env` | **Não** |

Gerar/atualizar secrets Spring:

```powershell
copy local\.env.example local\.env
# editar local\.env
.\scripts\sync-local-secrets-from-env.ps1
```

Docker Compose (`infra/`) pode usar `infra/.env` (mesmas chaves Postgres/Kafka).

Aprovação de reembolso: `ACME_APPROVAL_PASSWORD`, `ACME_APPROVAL_TOKEN_SECRET` e `ACME_APPROVAL_PUBLIC_BASE_URL` no usuário do Windows e em `local/.env` / `local/application-secrets.yml`.

Reembolso Stripe: `ACME_STRIPE_SECRET_KEY` em `local/.env` / `local/application-secrets.yml`, lida pelo MCP em `acme.stripe.secret-key`.

Secrets e JDBC inbox: **inbox-core** (`acme-lab-secrets-import.yml`, `acme-lab-inbox-connect.yml`).