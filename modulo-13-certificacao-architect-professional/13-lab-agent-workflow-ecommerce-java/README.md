# Lab 13 — Agent Workflow E-commerce (Java)

Porta do [lab 11](../11-lab-agent-workflow-ecommerce/) para **Spring Boot 3.4**, **Spring AI 2.1** (Anthropic) e **Anthropic Java SDK 3.5**.

Plano: [docs/MIGRATION-PLAN.md](docs/MIGRATION-PLAN.md) · Epics: [docs/IMPLEMENTATION-PLAN.md](docs/IMPLEMENTATION-PLAN.md) · Debug: [docs/DEBUGGING.md](docs/DEBUGGING.md) · ADRs: [docs/ADR/](docs/ADR/README.md).

CI: GitHub Actions `lab13-maven-verify` no monorepo (`mvn verify` sem API key).

## Módulos Maven

| Módulo | Artefato | Função |
|--------|----------|--------|
| `agent-core/` | `agent-core` | Tool loop, policy, hooks, HITL, observability |
| `caseflow/` | `caseflow` | `CaseRunner`, prompts lead, relatórios |
| `app/` | `lab-agent-workflow-app` | CLI (`LabCommand*`) + harness + boot jar |
| `mcp-ecommerce-server/` | `lab-ecommerce-mcp-server` | Servidor MCP ecommerce (stdio, JDBC EverShop) |
| `inbox-core/` | `inbox-core` | JPA `emails` + `email_triage_runs` (`ecommerce_inbox`) |
| `inbox-obs/` | `inbox-obs` | JDBC `ecommerce_obs.process_events` |
| `inbox-producer/` | `inbox-producer` | Pool `data/inbox/*.eml` → Postgres → Kafka `emails.queue` |
| `inbox-consumer/` | `inbox-consumer` | Kafka → lead (`CaseRunner` + MCP) + `email_triage_runs` |

## Variáveis de ambiente

| Variável | Obrigatória | Uso |
|----------|-------------|-----|
| `ANTHROPIC_API_KEY` | Sim (lead/router/harness live) | Spring AI Anthropic |
| `EVERSHOP_POSTGRES_PASSWORD` | Sim (MCP / pedidos) | JDBC EverShop `:5441` |
| `HARNESS_DRY_RUN` | Harness / casos com gate | `1` ou `true` — nega `process_refund` real, conta `would_execute` |
| `ACME_NODE_LAB_ROOT` | Não | Raiz do lab 11 (default `../../11-lab-agent-workflow-ecommerce` a partir de `inbox-*`) |
| `ACME_MCP_SERVER_JAR` | Não | Caminho do jar MCP Java |
| `ACME_LEAD_MODEL` | Não | Override do modelo (`acme.lab.lead-model`) |
| `ACME_ORCHESTRATED_CASE` | Não | `true` — força fluxo `--orchestrated` sem flag CLI |
| `ACME_INBOX_TRIAGE_MODE` | Consumer | `router` (default), `lead`, `stub` |
| `INBOX_POSTGRES_PASSWORD` | Consumer/producer | `ecommerce_inbox` |
| `OBS_POSTGRES_PASSWORD` | Consumer | `ecommerce_obs` |
| `KAFKA_BOOTSTRAP_SERVERS` | Inbox | default `localhost:9094` |
| `KAFKA_MAX_RETRIES` | Consumer | republish / DLQ |

## JDK 25 (obrigatório)

Reactor compila com `release 25`. **Maven, Eclipse e `java -jar` usam JDK 25+** (Spring Boot 4.2 suporta até Java 27).

| Onde | Como |
|------|------|
| Maven CLI | `mvn-jdk25.cmd install -DskipTests` ou `. .\scripts\env-jdk25.ps1` |
| Eclipse | `eclipse/JDK.md` — `-vm` JDK 25, **Maven → Java** = 25 |
| Verificar | `java -version` → **25.x** |

## Pré-requisitos

- JDK 25+, Maven 3.9+
- Node 20+ só se usar MCP Node (`spring.profiles.active=mcp-node`)
- Infra: `docker compose` no lab 11 (Postgres, Kafka, EverShop)

## Build

```cmd
mvn-jdk25.cmd -q install -DskipTests
mvn-jdk25.cmd -q -pl mcp-ecommerce-server package
```

## Eclipse

Workspace **fora** desta pasta (evita “Invalid project description”): ver [docs/ECLIPSE.md](docs/ECLIPSE.md) e o atalho na área de trabalho.

## Executar um caso (paridade `npm run case`)

```bash
export ANTHROPIC_API_KEY=...
export HARNESS_DRY_RUN=1   # opcional: gate nega process_refund; conta would_execute
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--case=../11-lab-agent-workflow-ecommerce/data/harness/inbox/10002-r1.eml"
# orquestração (lookup + payment em paralelo, depois lead): --orchestrated
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--case=.../10001-r1.eml --orchestrated"
```

Relatório: `data/cases/<caso>.json` (`metrics.turn_usage`, `tools_invoked[]` com nome curto MCP + ok/input/result truncados) · auditoria: `data/audit/sdk-runner.jsonl`.

### HITL refund (paridade `refund-gate.mjs`)

Avaliar política (JSON na stdout; exit `0` se executaria, `2` se bloqueado):

```bash
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--refund-gate-eval --order 10001 --amount 5490 --reason defect"
```

Aprovação humana interativa (digite `APROVAR`; grava arquivo em `policy/approvals/` no lab 11):

```bash
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--refund-gate-approve --order 10005 --amount 126800 --reason defect --approver Nome --ttl-hours 24"
```

Com `--refund-gate-eval` também aceita JSON inline: `--refund-gate-eval '{"orderId":"10001",...}'` (campos conforme `RefundRequest`).

Harness de acerto (fase 5):

```bash
export HARNESS_DRY_RUN=1
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--harness --runs 1 --only 10001"
# ou --live (mesmo gate HITL; dispensa HARNESS_DRY_RUN no env)
```

Cada run append `data/model-reliability/scores.jsonl` (lab 11). Resumo: `--model-reliability`.

IT com API real (fora do `mvn verify` default):

```bash
export ANTHROPIC_API_KEY=... HARNESS_DRY_RUN=1
mvn -q -pl app -Plive-llm test
```

MCP padrão: `java -jar mcp-ecommerce-server/target/lab-ecommerce-mcp-server-*-exec.jar` (fat jar; o `.jar` sem `-exec` é fino e não tem `Main-Class`). Antes do consumer: `mvn-jdk25.cmd package -pl mcp-ecommerce-server -am -DskipTests`. Legado Node: `mvn -pl app spring-boot:run -Dspring-boot.run.profiles=mcp-node`.

## Inbox pipeline (paridade `apps/inbox-pipeline`)

```bash
# Producer (uma varredura)
mvn -q -pl inbox-producer spring-boot:run -Dspring-boot.run.arguments=--sync

# Consumer (processo contínuo; `ANTHROPIC_API_KEY` + jar MCP)
mvn -q -pl inbox-consumer spring-boot:run

### Modos de triagem (`ACME_INBOX_TRIAGE_MODE`)

| Modo | Comportamento |
|------|----------------|
| `router` (default) | Multi-turn Spring AI + MCP; deny `process_refund`; grava `email_triage_runs` |
| `lead` | Mesmo motor que `--case` (`CaseRunner` monolítico) |
| `stub` | Sem LLM; útil para testar Kafka/Postgres |

```bash
ACME_INBOX_TRIAGE_MODE=lead mvn -q -pl inbox-consumer spring-boot:run
ACME_INBOX_TRIAGE_MODE=stub mvn -q -pl inbox-consumer spring-boot:run
```

Falhas: republish em `emails.queue` ou DLQ `emails.queue.dlq` após `KAFKA_MAX_RETRIES`. Timeline: `ecommerce_obs.process_events` por `email_id`.

Jar app bootável: `app/target/lab-agent-workflow-app-*-exec.jar`.

`ACME_NODE_LAB_ROOT` aponta para a raiz do lab 11 se o caminho relativo não servir.

## Stack

| Artefato | Uso |
|----------|-----|
| `spring-ai-starter-model-anthropic` | `ChatModel` / Haiku |
| `spring-ai-starter-mcp-client` | tools MCP ecommerce (stdio) |
| `anthropic-java` | Messages API direta (streaming / casos avançados) |