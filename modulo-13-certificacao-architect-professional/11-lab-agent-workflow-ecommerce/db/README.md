# db/ — Postgres do lab (ordem de aplicação)

Container: `lab-inbox-postgres` (porta host **5440**, ver `config/lab-ports.json`), definido em `docker-compose.yml`.
Bancos: `ecommerce_inbox` (inbox relacional) e `ecommerce_obs` (observabilidade).

## Ordem

| Ordem | Arquivo | Banco | Quando roda |
|---|---|---|---|
| 1 | `init/000_create_obs_db.sh` | cria `ecommerce_obs` + `process_events` | entrypoint do Docker, só no primeiro boot do volume |
| 2 | `init/001_inbox.sql` … `init/008_email_send_idempotency.sql` | `ecommerce_inbox` | idem (use `bash db/apply.sh --with-init` só em banco vazio) |
| 3 | `obs/000_database.sql` | `postgres` | `db/apply.sh` (idempotente) |
| 4 | `obs/001_process_events.sql` | `ecommerce_obs` | `db/apply.sh` (idempotente) |
| 5 | `roles/010_claude_ro.sql` | `postgres` | `db/apply.sh`; pede a senha em tempo de execução |
| 6 | `roles/020_grants_inbox.sql` | `ecommerce_inbox` | `db/apply.sh` |
| 7 | `roles/021_grants_obs.sql` | `ecommerce_obs` | `db/apply.sh` |

`init/` não é reaplicado pelo `apply.sh` porque os scripts 001–008 não são idempotentes.
Mudança de schema: novo arquivo `init/NNN_*.sql` e aplicação manual no banco vivo.

## Comandos

```powershell
# Windows — volume novo + init + obs + seed harness
.\db\apply-full.ps1 -RecreateVolume -SkipRoles -WithSeed
.\db\apply-full.ps1 -SkipRoles          # só repara obs/inbox sem apagar volume
```

```bash
bash db/apply.sh                       # obs + roles (pede a senha do claude_ro)
bash db/apply.sh --skip-roles          # só obs
CLAUDE_RO_PASSWORD=... bash db/apply.sh   # senha via ambiente (não grava em arquivo)
bash db/apply.sh --with-init           # init/*.sql em banco vazio (Git Bash)

bash db/dump.sh                        # dump -Fc dos dois bancos + globals em data/backups/ (gitignored)
bash db/restore.sh data/backups/ecommerce_obs-<ts>.dump ecommerce_obs --yes
```

## Segredos

- A senha do `claude_ro` nunca entra no repo. Ela vem de `CLAUDE_RO_PASSWORD` ou de prompt.
- Os dumps têm dados de e-mail e de cliente. Ficam em `data/` (gitignored) e não vão para commit.
- Para o MCP `postgres_ro`, defina `PG_RO_URL` no ambiente do usuário, não no `.env`:

```powershell
[Environment]::SetEnvironmentVariable("PG_RO_URL", "postgres://claude_ro:<SENHA>@localhost:5440/ecommerce_inbox", "User")
```

O servidor lê um único banco por URL. As tabelas de `ecommerce_obs` (`process_events`) exigem uma segunda conexão.
