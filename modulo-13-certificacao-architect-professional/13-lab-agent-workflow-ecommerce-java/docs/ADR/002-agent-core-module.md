# ADR-002: Módulo Maven `agent-core`

## Status

Aceito — implementado como módulos Maven `agent-core` + `caseflow` (2026). `app` mantém só CLI + `eval`; `inbox-consumer` não depende mais do jar bootável.

## Contexto

Hoje `inbox-consumer` depende do JAR `app` para `CaseRunner`, `ToolLoopEngine` e políticas. Isso:

- Puxa CLI e `CommandLineRunner` no classpath do consumer
- Dificulta testes unitários do loop sem subir contexto Spring Boot completo
- Aumenta acoplamento entre pipeline Kafka e runner interativo

O [IMPLEMENTATION-PLAN](../IMPLEMENTATION-PLAN.md) (Epic A.5) prevê um JAR sem `@SpringBootApplication`.

## Decisão

Criar módulo **`agent-core`** com:

```text
agent-core/
  com.acme.lab.agent      # ToolLoopEngine, perfis router/lead/subagent
  com.acme.lab.policy     # ToolPermissionPolicy, ToolCallbackFactory
  com.acme.lab.hooks      # cadeia de hooks
  com.acme.lab.observability.llm
```

`app` e `inbox-consumer` dependem de `agent-core`; `app` mantém CLI (`LabCommand*`), `CaseRunner`, harness.

## Migração incremental

1. Congelar APIs públicas (`ToolLoopRequest`, `AgentRole`, factory).
2. Mover pacotes com `mvn` module + ajustar imports.
3. Consumer passa a depender só de `agent-core` + adaptadores inbox.

## Alternativas rejeitadas

| Alternativa | Motivo |
|-------------|--------|
| Manter tudo em `app` | Consumer acoplado ao boot jar; deixa de escalar para Epic G/H |
| Biblioteca externa genérica | Over-engineering; escopo é paridade lab 11 |

## Consequências

- **Positivo:** Fronteiras claras; CI mais rápido em testes de policy/hooks.
- **Negativo:** Refactor mecânico grande; risco de ciclo Maven se `caseflow` misturar com agent.
- **Critério de pronto:** `inbox-consumer` não importa `com.acme.lab.cli.*`.

## Referências

- IMPLEMENTATION-PLAN §4.1, Epic A.5, risco §9