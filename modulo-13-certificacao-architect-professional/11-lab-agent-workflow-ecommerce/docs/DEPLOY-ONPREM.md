# Deploy on-prem híbrido (Windows)

Produção demo na máquina local: EverShop (`loja.guardiaofamilia.com.br`) + inbox agent (poll/consume). Exposição pública só via **Cloudflare Tunnel**. E-mail: Cloudflare Email Routing → Worker → KV → `inbox:poll` (sem tunnel).

## Layout

| Peça | Onde | Porta |
|------|------|-------|
| Postgres inbox + Kafka | lab 11 `docker compose` | 5434 / 9092 |
| Postgres EverShop | lab 12 `docker compose` | 5435 |
| EverShop | `12-…/store` pm2 `lab-evershop` | 3001 |
| inbox poll / consume | lab 11 pm2 | — |
| cloudflared | serviço Windows / `tunnel run` | → 3001 |

Secrets só em `.env` (lab 11 e `store/.env`). `config/infra.json` usa `passwordEnv`.

## Boot (login Windows)

1. Docker Desktop → **Start when you log in**.
2. Startup folder: VBS ocultos (`LabEcommerceInfraUp.vbs` + `LabEcommerceCloudflared.vbs`) — sem prompts.
   - Re-registrar: `ops/host/compose/register-docker-boot.ps1` e `ops/host/tunnel/register-cloudflared-startup.ps1`
3. pm2: `ops/host/windows/register-pm2-hidden-startup.ps1` (Startup **oculto**; não use `pm2-windows-startup` — abre console `C:\BEES\node`). Apps com `windowsHide: true`; patch EverShop no `postinstall`/`build` (`npm run patch:windows-hide`).

Manual se Startup falhar:

```powershell
cd …\11-lab-agent-workflow-ecommerce
powershell -File ops/host/compose/infra-up-all.ps1
pm2 resurrect
# ou:
pm2 start ecosystem.config.cjs
cd …\12-lab-ecommerce-evershop\store
pm2 start ecosystem.config.cjs
pm2 save
```

## EverShop prod

```powershell
cd …\12-lab-ecommerce-evershop\store
npm run build   # inclui fix-windows-chunk-imports (bug \12-lab → octal escape no admin)
pm2 start ecosystem.config.cjs   # lab-evershop, PORT=3001
# se admin mostrar "Octal escape sequences…": npm run fix:chunks && pm2 restart lab-evershop
```

`config/default.json` → `homeUrl`: `https://loja.guardiaofamilia.com.br`. Admin: `/admin` (senha em `store/.env`). Manter lab-email ON; SMTP core OFF.

## Pipeline suporte (pm2)

Lab 11 `ecosystem.config.cjs`:

- `lab-inbox-poll` → `.claude/skills/inbox-sync/scripts/poll_inbox.mjs`
- `lab-inbox-consume` → `.claude/skills/inbox-consume/scripts/consume_queue.mjs`

### Auth Claude fora do Cursor (obrigatório)

O router usa `claude --bare -p`. Em bare mode o CLI **ignora** `/login` e `CLAUDE_CODE_OAUTH_TOKEN`. Sem `ANTHROPIC_API_KEY` no `.env`, o consumer sobe e triage fica com `toolsCalled: []` / sem reply.

1. Coloque `ANTHROPIC_API_KEY=sk-ant-…` no `.env` do lab 11 (Console Anthropic).
2. Valide headless:

```powershell
npm run inbox:auth:verify
# esperado: OK headless: PONG
```

3. Recarregue o PM2 **pelo ecosystem** (não só `restart` — precisa reler `.env`):

```powershell
pm2 delete lab-inbox-poll lab-inbox-consume
pm2 start ecosystem.config.cjs
pm2 save
```

4. Confira no boot: `[consumer] … auth=api_key`. Sem key → exit 1 (FATAL).

Logs: `logs/inbox-*.log`. HITL: `policy/hitl-refund.yaml` (operador na máquina).

## Cloudflare Tunnel

Hostname: `loja.guardiaofamilia.com.br` → `http://127.0.0.1:3001`.

### Opção A — script (login browser)

```powershell
powershell -ExecutionPolicy Bypass -File ops/host/tunnel/setup-cloudflared-tunnel.ps1
```

Gera `%USERPROFILE%\.cloudflared\config.yml` (ver `config/cloudflared.loja.yml.example`). SSL zone: **Full (strict)**.

### Opção B — token (remoto / cloudflared) — preferida nesta máquina

Tunnel `lab-evershop-prod` (ingress remoto → `127.0.0.1:3001`). Token em `%USERPROFILE%\.cloudflared\lab-evershop-prod.token` (não commitar).

```powershell
cloudflared tunnel run --token (Get-Content $env:USERPROFILE\.cloudflared\lab-evershop-prod.token -Raw)
# serviço Windows (PowerShell Admin):
cloudflared service install (Get-Content $env:USERPROFILE\.cloudflared\lab-evershop-prod.token -Raw)
```

Sem Admin: Startup `LabEcommerceCloudflared.cmd` (criado no cutover).

DNS: `cloudflared tunnel route dns lab-evershop-prod loja.guardiaofamilia.com.br` (CNAME proxied). SSL zone: **Full** (origem HTTP local).

E-mail **não** usa tunnel.

## Backup Postgres

```powershell
powershell -File ops/host/postgres/backup-pg.ps1
# → data/backups/inbox-*.sql + evershop-*.sql
```

Agendar diário (Task Scheduler) se quiser.

## Rotação de secrets

1. **PG / admin:** `node ops/host/secrets/rotate-secrets.mjs` → `docker compose down -v` (lab 11 + 12) → `infra:up` → reaplicar schema se init falhar (abaixo) → `store`: `setup:lab` + `seed`.
2. **API tokens** (Anthropic, Cloudflare): dashboard → colar no `.env` lab 11 → `pm2 restart all`.

### Schema inbox após volume novo

Se `ecommerce_obs` ou tabelas faltarem (init `.sh` às vezes falha no Docker Desktop):

```powershell
# criar DB obs + process_events + SQL em db/init/*.sql
# (ver scripts no runbook / histórico: apply 001–008 em ecommerce_inbox)
```

Ou recriar volume e conferir logs do container `lab-inbox-postgres`.

## Health checklist

```powershell
docker compose -f …/11-…/docker-compose.yml ps
docker compose -f …/12-…/docker-compose.yml ps
pm2 status
# tunnel
Get-Service cloudflared -ErrorAction SilentlyContinue
# ou processo cloudflared
curl.exe -I https://loja.guardiaofamilia.com.br
curl.exe -I http://127.0.0.1:3001
npm run inbox:timeline   # lab 11, se script existir
```

Cutover esperado:

1. Docker healthy.
2. `https://loja…` storefront + `/admin`.
3. Pedido → purchase-confirmation (lab-email).
4. Inbound `suporte@` → poll ≤60s → consume → reply (`redact_pii`).
5. Ownership mismatch → sem refund; titular baixo valor OK.
6. Reboot → Docker + pm2 + tunnel sobem; revalidar.

## git pull + rebuild

```powershell
git pull
cd …/11-lab-agent-workflow-ecommerce && npm ci
cd …/12-lab-ecommerce-evershop/store && npm ci && npm run build
pm2 restart all
```

## Limites

Máquina pessoal = demo/lab, não HA. Downtime em reboot/update Windows. Mitigações: Startup, pm2 autorestart, backup, health acima.
