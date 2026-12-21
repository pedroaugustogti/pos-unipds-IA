# Inbox — JPA ↔ Postgres (`ecommerce_inbox`)

Scripts: `11-lab-agent-workflow-ecommerce/db/init/*.sql`. Aplicar com `db/apply-full.ps1`.

| Entidade Java | Tabela | Script | FK |
|---------------|--------|--------|-----|
| `InboxEmailEntity` | `emails` | `002` + `004`–`007`, `009` | — |
| `EmailReplyEntity` | `email_replies` | `003` | `email_id` → `emails.id` |
| `EmailTriageRunEntity` | `email_triage_runs` | `006` | `email_id` → `emails.id` |

Sem entidade JPA (Node / legado / JDBC):

| Tabela | Script | Uso |
|--------|--------|-----|
| `inbox_messages`, `inbox_events` | `001` | migração `.eml` lab 11 |
| `email_send_idempotency` | `008` | MCP Java `SendEmailService` (JDBC) |

Obs (`ecommerce_obs`): `process_events` — `inbox-obs` / `ProcessEventWriter` (JDBC), `db/obs/001_process_events.sql`.

Enum PG `email_attendance_status` = `EmailAttendanceStatus` (strings idênticas).

`spring.jpa.hibernate.ddl-auto=validate` em `acme-lab-inbox-connect.yml` — boot falha se faltar tabela/coluna das entidades.

No log Hibernate, a URL deve ser **`ecommerce_inbox`**, não `ecommerce_obs` (JPA). Se aparecer `ecommerce_obs`, faltava `@Primary` no datasource inbox (`InboxPrimaryDataSourceConfiguration`).

Erro `missing table [public.email_replies]` com URL `ecommerce_obs` → datasource JPA errado (acima). Com URL `ecommerce_inbox` → schema incompleto. Reparar:

```powershell
cd 11-lab-agent-workflow-ecommerce
.\db\apply-full.ps1 -SkipRoles
```

`-RecreateVolume` só se quiser zerar dados.