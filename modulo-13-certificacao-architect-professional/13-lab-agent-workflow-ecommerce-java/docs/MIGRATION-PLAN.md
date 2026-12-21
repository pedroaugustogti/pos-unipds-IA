# Plano de migração — lab 11 (Node) → lab 13 (Java)

Objetivo: reproduzir o fluxo do [11-lab-agent-workflow-ecommerce](../11-lab-agent-workflow-ecommerce) com **Spring Boot 3.4**, **Spring AI 2.1** (Anthropic + tool loop) e **Anthropic Java SDK** onde fizer sentido, mantendo a mesma infra (Postgres, Kafka, EverShop) e políticas no lab 11.

**Documentação relacionada**

| Doc | Conteúdo |
|-----|----------|
| [IMPLEMENTATION-PLAN.md](IMPLEMENTATION-PLAN.md) | Epics A–H, waves, DoD, checklist paridade |
| [DEBUGGING.md](DEBUGGING.md) | Onde olhar logs, audit, pacotes |
| [ADR/](ADR/README.md) | Decisões de arquitetura |

## 1. Mapa de equivalência

| Lab 11 (Node/TS) | Lab 13 (Java) | Estratégia |
|------------------|---------------|------------|
| `sdk/src/run-case.ts` | `caseflow.CaseRunner` + `cli.CaseRunCommand` | `ToolLoopEngine` + HITL/hooks ([ADR-001](ADR/001-tool-loop-engine.md)) |
| `sdk/prompts/lead.md` | `resources/prompts/lead.md` | Mesmo contrato JSON final |
| `.claude/agents/*` | `SubagentRunner` + `prompts/agents/*` | Opcional `--orchestrated` ([ADR-005](ADR/005-orchestrated-case-optional.md)) |
| `mcp/ecommerce-server.mjs` | `mcp-ecommerce-server` (jar stdio) | Default Java; profile `mcp-node` legado |
| Hooks + gate refund | `hooks.*` + `RefundGateService` | `HookedToolCallbacks` / factory por papel |
| `apps/inbox-pipeline` | `inbox-producer` / `inbox-consumer` | Kafka + JDBC + triage lead/router/stub |
| `lib/eval/run-harness.mjs` | `eval.AccuracyHarnessService` + `cli.HarnessCommand` | `acerto-cases.json` no lab 11 |
| `model-reliability-store` | `eval.reliability.ModelReliabilityStore` | JSONL em `data/model-reliability/` |
| `workers/email-ingress` | Sem mudança inicial | Worker permanece no lab 11 |
| Claude Agent SDK | Não 1:1 | Spring AI + orquestração Java opcional |

## 2. Stack alvo (versões)

| Componente | Versão | Notas |
|------------|--------|--------|
| JDK | 25 | LTS (compiler `release` 25; Spring Boot 4.2) |
| Spring Boot | 3.4.2 | BOM |
| Spring AI | 2.1.0 | Anthropic + MCP client |
| Anthropic Java SDK | 3.5.0 | Streaming / casos avançados |
| Kafka | spring-kafka | `emails.queue` |
| Postgres | JDBC/JPA + Flyway | inbox + obs + EverShop |
| MCP | Spring AI stdio | `java -jar lab-ecommerce-mcp-server` |

## 3. Fases de entrega

### Fase 0 — Scaffold

- [x] Maven multi-módulo + `LabApplication`
- [x] `application.yml` (Anthropic, MCP)
- [x] CI: `mvn verify` — workflow [lab13-maven-verify.yml](../../../.github/workflows/lab13-maven-verify.yml)

### Fase 1 — Runner (`npm run case`)

- [x] `LeadResultParser` + `CaseReportWriter` / `CaseReportPublisher`
- [x] `ToolPermissionPolicy` + `ToolCallbackFactory` ([ADR-003](ADR/003-tool-permissions-yaml.md))
- [x] MCP Java stdio default
- [x] `ToolLoopEngine` + `LeadToolLoop`
- [x] `ToolConversationIntegrity`
- [x] CLI unificada: `LabCommandDispatcher`

### Fase 2 — HITL e auditoria

- [x] `--refund-gate-eval` / `--refund-gate-approve` (`RefundGateCommand`)
- [x] `data/audit/sdk-runner.jsonl` (`CaseAuditLogger`)
- [x] Hooks refund / send_email / audit MCP

### Fase 3 — Pipeline inbox

- [x] Producer / consumer / core / obs
- [x] Modos `stub` | `lead` | `router` (`ACME_INBOX_TRIAGE_MODE`)
- [x] DLQ + `process_events`
- [x] `email_replies` no brief do router
- [x] Scorecard reliability no **consume** (`RouterReliabilityScorer` + `route.tools` / trace MCP)
- [x] Harness lead: `tool_args` via `ToolInvocationTrace` + `HarnessReliabilityRecorder`
- [x] Producer: eventos `sync_*` via `inbox-obs` (`SyncAndEnqueueService`)

### Fase 4 — MCP em Java

- [x] Core EverShop + reports + `send_email` (file outbox + JDBC inbox)
- [x] Templates e-mail via `node-lab-root`
- [ ] Ingress Cloudflare / wrangler (permanece lab 11)

### Fase 5 — Harness e qualidade

- [x] `AccuracyScorer` + `--harness` (`AccuracyHarnessService`)
- [x] Tokens/custo no relatório de caso (`CostEstimator`, `models.json`)
- [x] `ModelReliabilityStore` + `--model-reliability`
- [x] IT live: profile `live-llm` (excluído do `verify` default)

### Fase 6 — CCAR / modularização

- [x] `--orchestrated` + `CaseOrchestrator` (trace MCP em subagents + merge no harness)
- [x] Módulos `agent-core` + `caseflow`; consumer sem dep. em `app` ([ADR-002](ADR/002-agent-core-module.md))

## 4. Riscos e decisões

1. **Agent SDK ≠ Spring AI** — skills viram serviços Java ou prompts; ver IMPLEMENTATION-PLAN §1.2.
2. **Config compartilhada** — [ADR-004](ADR/004-shared-config-lab11.md); definir `ACME_NODE_LAB_ROOT` se o layout divergir.
3. **Segredos** — só env; nunca commitar keys.
4. **MCP flake em IT** — preferir jar in-process nos testes de integração.

## 5. Módulos Maven e pacotes

| Módulo | Responsabilidade |
|--------|-------------------|
| `agent-core` | `com.acme.lab.agent`, `policy`, `hooks`, `hitl`, `observability` |
| `caseflow` | `CaseRunner`, `caseflow.report.*`, orquestração |
| `model-reliability` | `eval.reliability.*` (scorecard JSONL) |
| `app` | `cli`, `eval` (harness), `LabApplication` |
| `inbox-core` | JPA inbox, `inbox.domain.triage.*` |
| `inbox-obs` | `process_events`, Observer pipeline |
| `inbox-producer` / `inbox-consumer` | sync Kafka + triage |
| `mcp-ecommerce-server` | MCP stdio EverShop |

```text
com.acme.lab.cli              # app
com.acme.lab.caseflow         # caseflow
com.acme.lab.inbox.*          # inbox-*
com.acme.lab.eval.reliability # model-reliability (+ adapters em app)
```

## 6. Comandos alvo

```bash
cd ../11-lab-agent-workflow-ecommerce && docker compose up -d

cd ../13-lab-agent-workflow-ecommerce-java
export ANTHROPIC_API_KEY=...
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--case=../11-lab-agent-workflow-ecommerce/data/harness/inbox/10001-r1.eml"

export HARNESS_DRY_RUN=1
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--harness --runs 1 --only 10001"

mvn -q -pl app -Plive-llm test   # IT com API key
```

Ver [README.md](../README.md) para env vars e inbox.

## 7. Critérios de “mesmo fluxo”

Para casos 10001, 10002, 10005 (`config/test/acerto-cases.json`):

1. Intake do `.eml` (From, assunto, corpo).
2. Tools com `claimant_email` coerente.
3. Política refund; `process_refund` só com gate (dry-run nunca persiste refund).
4. Resposta PT-BR sem PII completa.
5. JSON final com chaves esperadas pelo harness.
6. Router sem `process_refund` na factory.