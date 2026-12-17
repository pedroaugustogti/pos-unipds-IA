# Arquitetura — Agent Workflow E-commerce

```text
  Email Routing
       │
       ▼
  Worker workers/email-ingress ──▶ KV (config/inbox-poll.json)
       │
       ▼
  Skill inbox-sync (producer)
       │  apps/inbox-pipeline SyncAndEnqueue
       ▼
  PostgreSQL emails ──queued──▶ Kafka emails.queue
       │
       ▼
  Skill inbox-consume (consumer)
       │  TriageBrief (foco = último)
       ▼
                    ┌─────────────────────┐
  TriageBrief ─────▶│ Lead / email-triage │
                    │ Agent SDK query()   │
                    └──────────┬──────────┘
           ┌───────────────────┼───────────────────┐
           ▼                   ▼                   ▼
    Agent email-triage  Agent customer-lookup  Agent payment-check
    Skill email-intake  MCP lookup_customer    MCP lookup_order
                                               MCP verify_payment
           │                   │                   │
           └───────────────────┴───────────────────┘
                               ▼
                    Skill hitl-refund-gate
                    policy/hitl-refund.json
                               │
              ┌────────────────┴────────────────┐
              ▼                                 ▼
         amount ≤ limiar                   amount > limiar
              │                                 │
              ▼                                 ▼
     process_refund (ask)              HITL approval file
     + PostToolUse audit               + canUseTool /ask
                                               │
                                               ▼
                                        process_refund
                                               │
                                               ▼
                                      Skill compose-reply
```

## Camadas Claude Code (hierarquia)

| Camada | Artefato |
|--------|----------|
| Instruções | `CLAUDE.md` → `@AGENTS.md` → `@docs/architecture.md` |
| Local | `CLAUDE.local.md` (não versionado) |
| Permissions | `.claude/settings.json` allow/ask/deny |
| Subagents | `.claude/agents/*.md` |
| Skills | `.claude/skills/*/SKILL.md` + `scripts/` + `lib/` |
| Slash | `.claude/commands/*.md` |
| Rules path | `.claude/rules/*.md` |
| Hooks FS | `.claude/hooks/*.mjs` (Pre/PostToolUse) |
| Config | `config/inbox-poll.json` + `config/infra.json` |
| Workers | `workers/email-ingress/` (Email Routing → KV) |
| Infra | `docker-compose.yml` → Postgres + Kafka |
| Host | `ops/host/` — boot Windows, tunnel, backup, rotação de senha (fora do loop do agente) |
| Pipeline | `apps/inbox-pipeline` → producer/consumer SOLID |
| DB | `ecommerce_inbox` → `emails` / `email_replies` / `email_triage_runs` |
| Obs | `ecommerce_obs.process_events` → timeline por `email_id` + `ts` |
| MCP | `.mcp.json` + `mcp/ecommerce-server.mjs` |
| SDK | `sdk/src/run-case.ts` (mesmo cwd + settingSources project) |

## Padrões de engenharia

Canônico: `.claude/rules/engineering-standards.md` · resumo em `AGENTS.md` / `CLAUDE.md`.

### Layout corporativo (Claude SDK)

```text
CLAUDE.md / AGENTS.md / docs/architecture.md
.claude/rules/           # standards + domínio
.claude/skills/*/        # SKILL.md + scripts/ (finos)
apps/<pipeline>/src/
  domain/ ports/ adapters/ use-cases/ cli/
config/*.json            # IDs, brokers, limiares
workers/  mcp/  sdk/     # bordas do agente
ops/host/                # máquina: compose, tunnel, backup, secrets
db/init/                 # schema versionado
data/audit/              # JSONL observabilidade
```

### SOLID no pipeline

| Camada | Exemplo |
|--------|---------|
| domain | `buildTriageBrief`, `classifyIntent` |
| ports | `EmailRepository`, `InboxSource`, `QueuePublisher` |
| adapters | postgres / kafka / cloudflare / logging |
| use-cases | `SyncAndEnqueueEmail`, `ConsumeAndStartTriage` |
| cli | composition root (`sync.mjs`, `consume.mjs`) |

### Observabilidade — fases do inbox pipeline

Logger JSON (`service`, `phase`, `correlationId`, `durationMs`) → stdout + `data/audit/inbox-pipeline.jsonl` + **Postgres `ecommerce_obs.process_events`**.

Timeline: `npm run inbox:timeline -- <emailId>` (`ORDER BY ts ASC`).

| # | phase | Momento |
|---|-------|---------|
| 1 | `fetch_pending` / `fetch_raw` | leitura KV/FS |
| 2 | `db_insert` | `emails` PENDING |
| 3 | `kafka_publish` | `{ emailId }` em `emails.queue` |
| 4 | `db_mark_queued` | `queued=true` pós-ack |
| 5 | `kafka_consume` | consumer |
| 6 | `db_mark_consumed` | `IN_PROCESS` |
| 7 | `db_load_history` | email + replies |
| 8 | `prompt_injection_gate` | scan determinístico do extract; block → `CANCELLED` |
| 9 | `build_triage_brief` | foco = último; IDs + pontos |
| 10 | `model_route` | Claude + MCP (só se gate OK); custo: `config/router.json` (`haiku` + `--bare`) |
| 11 | `triage_start` | persist `email_triage_runs` |
| 12 | `retry` / `dlq_publish` | após `maxRetries` |

## Por que HITL em código

Prompt sozinho não é controle (D5). Aqui:

1. `prompt_injection_gate` — scan do extract antes do model router (`prompt-injection-guard.mjs`)
2. `send_email` — suporte reply-only (`support-*` + `email_id` live); checkout outbound (`purchase-confirmation` via EverShop `lab-email` / `order_placed`)
3. Política declarativa (`policy/`)
4. Skill com script `eval_policy.py`
5. PreToolUse `pre_refund_gate.mjs` (exit 2)
6. `permissions.ask` em `process_refund`
7. SDK `canUseTool` para lab headless
