# Acme Commerce — Support Workflow Lab

@AGENTS.md

Arquitetura detalhada: `docs/architecture.md`. Leia sob demanda, não carregue por padrão.

## Objetivo (lab CCAR-P)

Workflow **multi-agent + multi-tools** de suporte a e-commerce via **leitura de e-mail**: consulta de usuário, verificação de pagamento, refund automático **ou** HITL por política determinística. Espelha o projeto Claude.ai `agent_workflow`.

## Stack

- Claude Code (CLI) + hierarquia `CLAUDE.md` / `.claude/`
- MCP stdio: `.mcp.json` → `mcp/ecommerce-server.mjs`
- Agent SDK runner: `sdk/src/run-case.ts` (loop, `canUseTool`, hooks)
- Política: `policy/hitl-refund.yaml` (+ JSON runtime)

## Orquestração (lead)

1. Mapear frentes **antes** de qualquer `Agent` / Skill: intake → lookup → payment → gate → reply.
2. Spawn só as frentes necessárias; brief via Skill `subagent-brief` se paralelo.
3. **Refund / movimento de dinheiro** fica no lead + gate HITL — nunca no subagent.
4. Gaps → `AskUserQuestion` ou arquivo em `data/approvals/` — não inventar aprovação.

## Engenharia (obrigatório)

- Rule: `.claude/rules/engineering-standards.md` (SOLID + FS Claude SDK + logs por fase)
- Shared: `@AGENTS.md` · detalhe: `@docs/architecture.md`
- Skills orquestram; use-cases/adapters em `apps/` (ex. `apps/inbox-pipeline`)

## Segurança

- `process_refund` em `permissions.ask` + PreToolUse `pre_refund_gate.mjs`
- Deny: `.env`, force-push, `rm -rf`, pipe-to-shell
- PostToolUse: audit JSONL em `data/audit/`

## Inbox pipeline (KV/FS → DB → Kafka → triage)

- App: `apps/inbox-pipeline` (SOLID use-cases)
- Config: `config/inbox-poll.json` + `config/infra.json`
- Producer: Skill `inbox-sync` → `npm run inbox:sync` / `inbox:poll` (`-- --fs` lab)
- Consumer: Skill `inbox-consume` → `npm run inbox:consume` (TriageBrief, foco no último)
- Worker: `workers/email-ingress/` (`npm run worker:email:deploy`)
- Legacy migrate: `npm run inbox:migrate` (inbox_messages)

## Comandos úteis

- `/resolve-case data/inbox/01-refund-request.eml`
- `/approve-refund ORD-1001`
- `/inbox-sync` · `/inbox-sync poll` · `/inbox-consume`
