---
paths:
  - "agent-core/**"
  - "caseflow/**"
  - "app/**"
  - "mcp-ecommerce-server/**"
  - "inbox-*/**"
  - "model-reliability/**"
  - ".claude/hooks/**"
  - ".claude/skills/**"
---

# Engineering standards (lab, Java)

Valem para qualquer implementação neste projeto (pipeline, MCP, agent-core, hooks).

## Organização

- Lógica de negócio em Java (`agent-core`, `caseflow`, `inbox-core`); módulos de runtime (`app`, `mcp-ecommerce-server`, `inbox-*`) só fazem wiring Spring e I/O.
- Skills (`.claude/skills/*/SKILL.md`) só orquestram: chamam comandos `mvn` ou o CLI do `app`. Não duplicam regra de negócio.
- Config em `application*.yml` e `policy/*.json`, com `@ConfigurationProperties` tipado. Zero hardcode de IDs, hosts, topics ou limiares.
- Segredos ficam fora do repo (`local/`, `.env`). Não ler nem criar credenciais.
- Commits pequenos, sem merge direto em `main`.

## SOLID

| | |
|--|--|
| **S** | Um use-case / classe = uma responsabilidade |
| **O** | Estender por novos adapters, não editando o use-case |
| **L** | Adapters honram o contrato da interface (port) |
| **I** | Interfaces finas (persistência ≠ fila ≠ logger) |
| **D** | Use-cases dependem de ports; wiring só no composition root (`app`/cli) |

## Spring e build

- JDK 25; compilar e testar com `mvn-jdk25.cmd`. Não usar o `mvn` do PATH sem confirmar o JDK.
- Dependências gerenciadas pelos BOMs (`spring-boot-dependencies`, `spring-ai-bom`) no `pom.xml` raiz. Versões só em `<properties>`.
- Upgrade de Boot/Spring AI: ler as notas de migração e rodar `mvn test` no reactor inteiro antes de commitar.
- Testes de contexto Spring que precisam de Postgres ou Kafka ficam em profile ou IT; não quebrar `mvn test` default.

## Observabilidade

- Log estruturado JSON por fase: `ts`, `level`, `service`, `phase`, `correlationId`, `durationMs`, `error?`.
- Fases nomeadas e ordenadas (ex. `fetch_*` → `db_*` → `kafka_*` → `triage_*` → `retry`/`dlq_*`).
- Pipeline: persistir fases em `ecommerce_obs.process_events` (`email_id` + `ts` + `phase`).
- Falha: `level=error` + mensagem curta; retry/DLQ explícitos quando houver fila.

## Práticas

- Idempotência em ingestão/enqueue (chave natural / `source_*`).
- Ordem segura em filas: persistir → publicar → marcar estado (ex. `queued`).
- Preferir código determinístico a prompt para parse, gate e métricas.
- Mudança de schema = script novo em `infra/db/` aplicado no Postgres do lab.
