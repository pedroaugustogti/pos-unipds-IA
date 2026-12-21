# Secrets locais (gitignored)

| Arquivo | Commit? |
|---------|---------|
| `application-secrets.yml.example` | Sim (sem valores) |
| `application-secrets.yml` | **Não** |

Gerar/atualizar a partir de `lab/.env`:

```powershell
copy lab\.env.example lab\.env
# editar lab\.env
.\scripts\sync-local-secrets-from-env.ps1
```

Secrets e JDBC inbox vêm do **inbox-core** (`acme-lab-secrets-import.yml`, `acme-lab-inbox-connect.yml`), mesma cadeia do **inbox-producer** (`acme-lab-infra-defaults.yml` → secrets → inbox-connect).