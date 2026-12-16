---
paths:
  - "apps/**"
  - "sdk/**"
  - "mcp/**"
  - "workers/**"
  - ".claude/skills/**"
  - ".claude/hooks/**"
  - "db/**"
  - "config/**"
  - "ops/**"
---

# Engineering standards (lab)

Valem para **qualquer** implementação neste projeto (pipeline, MCP, SDK, Workers, Skills).

## Organização (Claude SDK filesystem)

- Skills finas: `.claude/skills/*/SKILL.md` + `scripts/` só orquestram o agente.
- Lógica de negócio em `apps/<nome>/` (ou `sdk/`, `mcp/`, `workers/`) — não engordar `SKILL.md`.
- Host (Docker, tunnel, backup, senha) em `ops/host/`. Não entra em Skill nem em `sdk/`.
- Config em `config/*.json` (+ schema); zero hardcode de IDs, hosts, topics, limiares.
- Slash commands em `.claude/commands/` apontam para Skills/scripts; não duplicam regras.
- Detalhe de layout: `docs/architecture.md`.

## SOLID

| | |
|--|--|
| **S** | Um use-case / módulo = uma responsabilidade |
| **O** | Extender via adapters novos; não editar use-case para cada fonte |
| **L** | Adapters honram o contrato do port |
| **I** | Ports finos (persistência ≠ fila ≠ logger) |
| **D** | Use-cases dependem de ports; wiring só no composition root (`cli/`) |

Padrão alvo: `domain/` → `ports/` → `adapters/` → `use-cases/` → `cli/`.

## Observabilidade

- Log **estruturado JSON** por fase: `ts`, `level`, `service`, `phase`, `correlationId`, `durationMs`, `error?`.
- Fases nomeadas e ordenadas (ex. pipeline: `fetch_*` → `db_*` → `kafka_*` → `triage_*` → `retry`/`dlq_*`).
- Audit append em `data/audit/*.jsonl` quando fizer sentido; nunca logar tokens/segredos/PII completa em stdout de demos.
- Pipeline: persistir fases em `ecommerce_obs.process_events` (`email_id` + `ts` + `phase`) — timeline ordenada por e-mail.
- Falha: `level=error` + mensagem curta; retry/DLQ explícitos quando houver fila.

## Práticas

- Idempotência em ingestão/enqueue (chave natural / `source_*`).
- Ordem segura em filas: persistir → publish ack → marcar estado (ex. `queued`).
- Preferir scripts determinísticos a prompt para parse/gate/métricas.
- Mudança de schema = `db/init/NNN_*.sql` + aplicar no Postgres vivo.
