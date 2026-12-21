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

Secrets e JDBC inbox: **inbox-core** (`acme-lab-secrets-import.yml`, `acme-lab-inbox-connect.yml`).