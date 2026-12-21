# Migração Node → Java (concluída)

O **lab 13** é o runtime oficial. Infra em **`infra/`**; config Spring/classpath; dados em `acme.lab.data-dir` ([ADR-007](ADR/007-spring-config-replace-lab-folder.md)).

**Docs:** [IMPLEMENTATION-PLAN.md](IMPLEMENTATION-PLAN.md) · [DEBUGGING.md](DEBUGGING.md) · [ADR/](ADR/README.md) · [infra/README.md](../infra/README.md)

## Equivalência histórica (referência)

| Antigo (Node/TS) | Lab 13 (Java) |
|------------------|---------------|
| `sdk/run-case` | `caseflow.CaseRunner` + CLI |
| `mcp/ecommerce-server.mjs` | `mcp-ecommerce-server` (HTTP `:8090`) |
| `apps/inbox-pipeline` | `inbox-producer` / `inbox-consumer` |
| Harness / reliability | `app` + `model-reliability` |
| `.claude` agents (opcional) | `--orchestrated` |

## Stack atual

| Componente | Versão / modo |
|------------|----------------|
| JDK | 25 |
| Spring Boot | 4.2 |
| Spring AI | MCP client HTTP + Anthropic |
| Postgres / Kafka | `infra/docker-compose.yml` |
| EverShop JDBC | módulo **12** (opcional, `:5441`) |

## Entregas (todas concluídas)

- [x] Tool loop, HITL, hooks, policy YAML
- [x] MCP Java + consumer/app remotos
- [x] Inbox producer/consumer (router/lead/stub)
- [x] Observability `process_events` + audit JSONL
- [x] Harness, model-reliability, `live-llm` IT
- [x] `agent-core` / `caseflow` modular
- [x] Autonomia reactor 13 (`infra/`, sem pasta `lab/`)

**Pendência operacional (fora do repo 13):** Worker Cloudflare ingress no stack legado; producer Java usa `acme-inbox-defaults.yml` (KV REST).

## Comandos

```bash
cd lab && docker compose up -d
cd ..
export ANTHROPIC_API_KEY=...
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--harness --runs 1 --only 10001"
mvn -q -pl mcp-ecommerce-server spring-boot:run
mvn -q -pl inbox-consumer spring-boot:run
```

## Critérios de paridade (harness)

Casos em `classpath:/harness/acerto-cases.json`: intake `.eml`, tools, gate refund, JSON final, router sem `process_refund` na factory.