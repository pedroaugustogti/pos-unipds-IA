# Debug do lab 13 (app)

## Onde começar

| Sintoma | Olhe primeiro |
|---------|----------------|
| CLI não reconhece argumentos | Log `lab_cli` → [`LabCommandDispatcher`](../app/src/main/java/com/acme/lab/cli/LabCommandDispatcher.java) |
| Caso `.eml` falha | Log `case_runner` → [`CaseRunner`](../app/src/main/java/com/acme/lab/caseflow/CaseRunner.java) |
| Loop de tools / max turns | Log `{channel}_tool_round` → [`ToolLoopEngine`](../app/src/main/java/com/acme/lab/agent/ToolLoopEngine.java) |
| Refund bloqueado | `policy_gate` no audit + [`RefundGateService`](../app/src/main/java/com/acme/lab/hitl/RefundGateService.java) |
| Harness de acerto | Log `harness` → [`AccuracyHarnessService`](../app/src/main/java/com/acme/lab/eval/AccuracyHarnessService.java) |

## Correlação (logs)

Durante um caso, MDC inclui:

- `lab.case_id` — nome do `.eml`
- `lab.trace_id` — igual ao campo `trace_id` no JSONL de auditoria
- `lab.channel` — `lead`, `subagent_lookup`, `subagent_payment`, etc.

No IDE ou terminal: filtre por `trace_id` ou `case_runner`.

## Auditoria (fonte de verdade por fase)

Arquivo (lab 11): `data/audit/sdk-runner.jsonl`

Fases úteis: `intake`, `PreToolUse`, `PostToolUse`, `policy_gate`, `llm.turn`, `case_end`.

## Relatório do caso

Após `--case=...`: `data/cases/<nome>.json` — `metrics.turn_usage`, `tools_invoked[]` (trace MCP), `result`, `problems`.

## Inbox pipeline (`process_events`)

Tabela `ecommerce_obs.process_events` — timeline por `email_id` (`ORDER BY ts`).

| Fase lab 11 | Fase Java (`wireName`) |
|-------------|-------------------------|
| `db_insert` | `sync_item_inserted` |
| `kafka_publish` | `kafka_publish` |
| `db_mark_queued` | `db_mark_queued` |
| `kafka_consume` | `kafka_consume` |
| `db_mark_consumed` | `db_mark_consumed` |
| `db_load_history` | `db_load_history` |
| `build_triage_brief` | `build_triage_brief` |
| `model_route_start` / `done` | `model_route_start` / `model_route_done` |
| `triage_start` | `triage_start` |

Módulos: `inbox-producer`, `inbox-consumer`, `inbox-obs`, `inbox-core`.

### Kafka ack (lab 13 Java)

| Lado | Comportamento |
|------|----------------|
| Producer | `KafkaTemplate.send().get(30s)` antes de `db_mark_queued` / evento `kafka_publish` |
| Consumer | `AckMode.RECORD`; commit quando `@KafkaListener` retorna; erros de triage → `republish` + ack da msg atual |
| Log idle | Consumer: `phase=` em WARN (use `LoggingPipelineEventListener=DEBUG` para timeline no console) |
| Fila vazia | `kafka-consumer-groups.sh --describe --group lab-inbox-triage-java` → LAG 0 |

## Pacotes (mapa mental)

```text
agent-core/       → agent, policy, hooks, hitl, observability (jar)
caseflow/         → CaseRunner, MonolithicCaseFlow, CaseOrchestrator, prompts
model-reliability/→ scorecard JSONL
app/cli/          → LabCommand* + LabCommandDispatcher
app/eval/         → harness, HarnessReliabilityRecorder
inbox-*/          → producer, consumer, obs, domain triage
```

Spring: `@Import(CaseflowConfiguration.class)` puxa `AgentCoreConfiguration`.

## Modos de execução de caso

- **Monolítico** (default): [`MonolithicCaseFlow`](../app/src/main/java/com/acme/lab/caseflow/MonolithicCaseFlow.java) + `prompts/lead.md`
- **Orquestrado**: `--orchestrated` → [`CaseOrchestrator`](../app/src/main/java/com/acme/lab/caseflow/CaseOrchestrator.java) (subagents paralelos + `lead-orchestrated.md`)

## Comandos úteis

```bash
# um caso
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--case=../11-lab-agent-workflow-ecommerce/data/harness/inbox/10001-r1.eml"

# harness dry-run
export HARNESS_DRY_RUN=1
mvn -q -pl app spring-boot:run -Dspring-boot.run.arguments="--harness --runs 1 --only 10001"
```

Decisões de desenho: [ADR/README.md](ADR/README.md).