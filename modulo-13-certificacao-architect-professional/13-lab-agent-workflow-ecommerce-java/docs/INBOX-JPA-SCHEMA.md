# Inbox JPA ↔ Postgres

Scripts: `lab/db/init/*.sql`. Aplicar: `lab/db/apply-full.ps1` (com `lab-inbox-postgres` up).

## Tabelas principais

| Tabela | Init | Notas |
|--------|------|--------|
| `emails`, `email_triage_runs` | `002`–`004` | fila + triagem |
| `email_replies` | `003` | outbound |
| `process_events` | `lab/db/obs/` | DB `ecommerce_obs` |

## Comandos

```powershell
cd lab
docker compose up -d
.\db\apply-full.ps1
```