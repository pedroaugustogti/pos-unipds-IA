# Lab — Agent Workflow E-commerce (Claude Code + Agent SDK)

Laboratório corporativo para **CCAR-P**: multi-agent, MCP tools, Skills, hooks `PreToolUse`/`PostToolUse`, política HITL e validação determinística. Espelha o projeto Claude.ai **`agent_workflow`** (suporte por e-mail → consulta → pagamento → refund).

Modelo de pastas alinhado a [`claude-md-hierarchy`](../../modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/exemplos/claude-md-hierarchy/).

```text
CLAUDE.md / AGENTS.md     # hierarquia de instruções
.mcp.json                 # MCP ecommerce (stdio)
config/inbox-poll.json    # ACCOUNT_ID, KV, emails, poll interval
config/infra.json         # Postgres inbox/obs + EverShop + Kafka
docker-compose.yml        # Postgres 16 + Kafka KRaft (inbox)
# EverShop DB: lab 12 → docker compose (porta 5441)
db/init/                  # SQL schema (inbox_messages / events)
.claude/
  settings.json           # permissions + hooks
  agents/                 # subagents
  skills/*/SKILL.md       # procedimentos + scripts
  commands/               # slash commands
  rules/                  # path / domínio
  hooks/                  # Pre/PostToolUse (código)
workers/email-ingress/    # Email Routing → KV Worker
policy/hitl-refund.yaml   # gate determinístico (+ .json runtime)
mcp/                      # MCP EverShop (config/mcp.json + infra.postgresEvershop)
sdk/                      # Agent SDK runner (HITL + hooks)
db/                       # SQL init (inbox + obs + idempotency)
docs/                     # arquitetura + mapa prova
```

## Fluxo do caso

```text
e-mail inbox
    → Skill email-intake (parse + intent)
    → Agent customer-lookup  (MCP lookup_customer)
    → Agent payment-check    (MCP lookup_order / verify_payment)
    → política HITL + PreToolUse gate
         ├─ auto  → process_refund (idempotente)
         └─ HITL  → approval file / canUseTool
    → Skill compose-reply
    → PostToolUse audit log
```

## Pré-requisitos

- [Claude Code](https://code.claude.com/) instalado (`claude --version`)
- Node 20+
- `ANTHROPIC_API_KEY` (só para o runner SDK)

```powershell
cd modulo-13-certificacao-architect-professional/11-lab-agent-workflow-ecommerce
npm install
copy CLAUDE.local.md.example CLAUDE.local.md
```

## Chave do router

O router do inbox (`apps/inbox-pipeline/src/adapters/llm/agent-router.mjs`) lê `LAB_ANTHROPIC_KEY` primeiro. Se ela estiver ausente ou vazia, usa `ANTHROPIC_API_KEY`. A chave resolvida é repassada ao processo `claude` como `ANTHROPIC_API_KEY` e nunca é impressa em logs.

## Uso no Claude Code (recomendado)

Guia passo a passo: [`docs/SETUP-CLAUDE-CODE.md`](./docs/SETUP-CLAUDE-CODE.md).

Abra **esta pasta** como projeto (cwd do lab — não a raiz do monorepo):

```powershell
cd ...\11-lab-agent-workflow-ecommerce
claude
```

No chat:

- `/resolve-case data/inbox/01-refund-request.eml`
- `/resolve-case data/inbox/02-refund-high-value.eml` → depois `/approve-refund ORD-2002`
- ou: “Processe o e-mail `data/inbox/03-payment-issue.eml` seguindo a política HITL”

Refund > limiar → Claude Code pede confirmação (`ask` em `process_refund`) **e** o hook `pre_refund_gate.mjs` bloqueia se não houver aprovação bound.

## Infra local (Postgres + Kafka)

```powershell
npm run infra:up
npm run inbox:sync -- --fs   # FS → emails → emails.queue
npm run inbox:consume        # consumer: TriageBrief (foco no último)
npm run inbox:timeline -- <emailId>  # process_events ordenados
npm run infra:ps
npm run infra:down
```

Pipeline: `apps/inbox-pipeline` · config [`config/infra.json`](./config/infra.json) (Postgres **5440** · Kafka **9094** · ver [`config/lab-ports.json`](./config/lab-ports.json)).  
DBs: `ecommerce_inbox` (e-mails + `email_send_idempotency`) · `ecommerce_obs` (`process_events`).  
Topics: `emails.queue` · `emails.queue.dlq`.

## Inbox ao vivo (`suporte@guardiaofamilia.com.br`)

Config: [`config/inbox-poll.json`](./config/inbox-poll.json) (`accountId`, `kvNamespaceId`, `email.*`, `poll.intervalSeconds`).  
Skill: `.claude/skills/inbox-sync/` · Worker: `workers/email-ingress/` · slash `/inbox-sync`.

```text
Email Routing → Worker lab-suporte-inbox → KV → npm run inbox:sync|poll → data/inbox/*.eml
```

```powershell
# sync pontual (CLOUDFLARE_API_TOKEN de API Tokens; OAuth MCP não serve no REST)
$env:CLOUDFLARE_API_TOKEN = "<token dashboard>"
npm run inbox:sync
npm run inbox:poll          # loop = poll.intervalSeconds
npm run worker:email:deploy # redeploy Worker (vars do wrangler.jsonc)
```

## Uso via Agent SDK

```powershell
npm run case -- data/inbox/01-refund-request.eml
npm run case -- data/inbox/02-refund-high-value.eml
# high-value: responder approve / deny no prompt HITL
```

## MCP → EverShop

Tools `lookup_*` / `verify_payment` / `process_refund` leem/escrevem o Postgres do lab 12.

- Conexão: `config/infra.json` → `postgresEvershop`
- Meta / audit: `config/mcp.json` · smoke: `config/test/smoke.json`
- Código em `mcp/src/` (sem host/senha/e-mail hardcoded)

```powershell
# lab 12 Postgres up
cd ../12-lab-ecommerce-evershop; docker compose up -d; cd ../11-lab-agent-workflow-ecommerce
npm run mcp:smoke          # fixtures em config/test/smoke.json
npm run mcp:inspect
```

IDs reais: `order_number`, `customer_id` / e-mail. Ver `mcp/README.md`.

## Smoke local (sem API)

```powershell
python .claude/skills/email-intake/scripts/parse_email.py data/inbox/01-refund-request.eml
python .claude/skills/hitl-refund-gate/scripts/eval_policy.py --order-id 10001 --amount-cents 3790 --reason-id cancel
npm run mcp:smoke
```

## Mapa CCAR-P

| Domínio | Artefato |
|---------|----------|
| D1 orquestrador / subagente | `CLAUDE.md`, `.claude/agents/` |
| D3 tools / MCP / least privilege | `.mcp.json`, `mcp/`, `settings.json` allow/ask |
| D5 HITL / governança | `policy/`, hooks `pre_refund_gate.mjs`, `sdk/src/hitl.ts` |
| D7 packaging / hooks / skills | `.claude/skills/`, hooks Pre/Post, `commands/` |

Detalhe: [`docs/study/study-map.md`](./docs/study/study-map.md) · arquitetura: [`docs/architecture.md`](./docs/architecture.md).
