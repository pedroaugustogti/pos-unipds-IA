# Plano de implementação — paridade arquitetura Claude (lab 11 → lab 13)

**Versão:** 0.1  
**Escopo:** `13-lab-agent-workflow-ecommerce-java`  
**Referência funcional:** `../11-lab-agent-workflow-ecommerce` (`docs/architecture.md`, `sdk/`, `apps/inbox-pipeline`, `.claude/`)

## 1. Norte e definição de pronto

### 1.1 Objetivo

Entregar no lab 13 o **mesmo comportamento observável** do lab 11 em produção (inbox + HITL + MCP + audit + harness), com runtime **Java headless** (Spring Boot), sem depender do Claude Code CLI nem do Agent SDK Node.

### 1.2 Fora de escopo (explícito)

| Item | Decisão |
|------|---------|
| Spawn de `Agent(...)` do Claude Code | Substituído por orquestração Java opcional (Epic G) |
| `Read` / `Grep` / `Bash` no runner headless | Não portar; skills viram serviços Java |
| Reimplementar Worker Cloudflare no Java | Reutilizar `workers/email-ingress` do lab 11 |
| Paridade byte-a-byte de logs Node | Paridade de **fases**, **campos** e **outcomes** |

### 1.3 Definition of Done (global)

Para cada caso `10001`, `10002`, `10005` em `config/test/acerto-cases.json`:

1. Lead (`--case`) e inbox (`ACME_INBOX_TRIAGE_MODE=lead|router`) produzem outcome esperado no harness.
2. `process_refund` só executa com gate + MCP; harness dry-run nunca persiste refund.
3. Router **não** expõe nem executa `process_refund`.
4. Audit: `data/audit/sdk-runner.jsonl` + `ecommerce_obs.process_events` com fases equivalentes ao lab 11.
5. Relatório de caso inclui `turn_usage` (input/output/cache_*) e custo estimado (`config/models.json`).
6. `mvn -q verify` verde (unit + contratos; E2E opcional em profile `live-llm`).

---

## 2. Visão arquitetural alvo

### 2.1 Runtimes (dois motores, um núcleo)

```text
                    ┌─────────────────────────────────────┐
                    │     agent-core (novo módulo JAR)     │
                    │  ToolLoopEngine + policies + hooks   │
                    └──────────────┬──────────────────────┘
           ┌───────────────────────┼───────────────────────┐
           ▼                       ▼                       ▼
   LeadCaseEngine            RouterTriageEngine      SubagentRunner (opc.)
   (run-case.ts)             (agent-router.mjs)      (.claude/agents)
           │                       │
           ▼                       ▼
      app (CLI)              inbox-consumer
```

**Regra:** `LeadToolLoop` atual evolui para `ToolLoopEngine` parametrizado por `AgentProfile` (lead vs router vs subagent).

### 2.2 Camadas transversais (composition root único)

```text
SyncMcpToolCallbackProvider
  → ToolPermissionFilter(role)
  → ToolHookChain (pre/post)
  → RefundPreToolHook (refund gate)
  → ToolCallback[] exposto ao loop
```

Toda entrada LLM (`CaseRunner`, `InboxRouterTriageService`, `InboxLeadTriageService`) usa **`ToolCallbackFactory.forRole(AgentRole)`**.

### 2.3 Fonte de verdade compartilhada (lab 11)

| Recurso | Path relativo | Consumidor Java |
|---------|---------------|-----------------|
| Política HITL | `policy/hitl-refund.json` | `RefundPolicyService` (existente) |
| Harness | `config/test/acerto-cases.json` | `AccuracyHarnessService` |
| Modelos/preço | `config/models.json` | `ModelCatalog`, `CostEstimator` (novo) |
| Router | `config/router.json` | `RouterProfile` (novo) |
| Templates e-mail | `mcp/.../templates` ou equivalente Node | `SendEmailService` (Epic E) |
| Infra | `docker-compose.yml` | README / CI |

---

## 3. Estado atual (baseline)

Paridade funcional Epics A–G está no checklist **§11**. Gaps de refactor operacional (não bloqueiam `mvn verify`):

| Área | Feito | Refactor restante |
|------|--------|-------------------|
| Tool surface | `ToolCallbackFactory` + `RefundPreToolHook` | — |
| Router inbox | `RouterTriageEngine` multi-turn | Fases `model_route_*` em `process_events` |
| Observabilidade | `turn_usage`, custo, `tools_invoked[]` | `stop_reason` / `refunds_confirmed` no relatório |
| Reliability | Router consume + harness parcial | Inbox modo `lead` + dimensões harness |
| Inbox obs | Observer + fases Java | Aliases lab 11 (`kafka_publish`, `db_load_history`, …) |
| Testes | Unit + `live-llm` | Testcontainers inbox; contrato subagent |

---

## 4. Estrutura Maven proposta

### 4.1 Novo módulo `agent-core`

**Motivo:** `inbox-consumer` já depende do `app` thin JAR; extrair loop + policy evita ciclo e permite testes sem Spring Boot completo.

```text
agent-core/          # jar, sem @SpringBootApplication
  com.acme.lab.agent
  com.acme.lab.policy
  com.acme.lab.hooks
  com.acme.lab.observability.llm

app/                 # depende agent-core; CLI + CaseRunner
inbox-consumer/      # depende agent-core + caseflow wiring
```

**Migração incremental:** Epic A pode começar dentro de `app` e mover classes quando `ToolCallbackFactory` estabilizar (Epic A.5).

### 4.2 Pacotes alvo

```text
com.acme.lab.agent
  ToolLoopEngine, AgentProfile, AgentRole, LoopResult, TurnUsage
  LeadCaseEngine, RouterTriageEngine
com.acme.lab.policy
  ToolPermissionPolicy, ToolCallbackFactory
com.acme.lab.hooks
  ToolHook, RefundPreToolHook, SendEmailPolicyHook, McpAuditHook
com.acme.lab.skills
  EmailIntakeService, TriageBriefBuilder (mover de consumer se compartilhado)
com.acme.lab.observability.llm
  TurnUsageCollector, CostEstimator, ModelCatalog
```

---

## 5. Epics, dependências e entregas

Legenda: **P** = pré-requisito | **DoD** = critério do epic

### Epic A — Tool surface unificada (permissions + factory)

**Objetivo:** Paridade `settings.json` allow/deny por papel.

| ID | Entrega | Detalhe |
|----|---------|---------|
| A.1 | `config/tool-permissions.yaml` | Roles: `lead`, `router`, `subagent_lookup`, `subagent_payment` |
| A.2 | `ToolPermissionPolicy` | Match por nome MCP (`lookup_order`, …) |
| A.3 | `ToolCallbackFactory` | filter → hooks → gate |
| A.4 | Wire `CaseRunner` | substituir `GatedToolCallbacks.wrap(raw)` por factory |
| A.5 | Testes `ToolPermissionPolicyTest` | router deny `process_refund`; lead allow com gate |

**P:** nenhum  
**DoD:** testes verdes; router não registra refund no array de tools.

---

### Epic B — Router com loop de produção

**Objetivo:** Paridade `agent-router.mjs`.

| ID | Entrega | Detalhe |
|----|---------|---------|
| B.1 | `AgentProfile.ROUTER` | `maxTurns` de `config/router.json`, model `ROUTER_MODEL` |
| B.2 | `RouterTriageEngine` | `ToolLoopEngine` + system `router-system.md` |
| B.3 | Refator `InboxRouterTriageService` | remover `ChatClient.call` único |
| B.4 | Eventos obs | `model_route_start` / `model_route_done` com `toolsCalled`, `turns` |
| B.5 | Parser intent/resolved | manter regex; alinhar com summary multi-turn |

**P:** Epic A  
**DoD:** triage router em caso fixture passa intent; nenhuma chamada refund em teste com mock tools.

---

### Epic C — Tool hooks (defesa em profundidade)

**Objetivo:** Paridade `sdk/hooks.ts` + regras router de `send_email`.

| ID | Entrega | Detalhe |
|----|---------|---------|
| C.1 | `ToolHook` interface | `beforeCall` / `afterCall`; pode short-circuit com JSON erro |
| C.2 | `RefundPreToolHook` | extrair lógica de `GatedToolCallbacks` (gate continua único) |
| C.3 | `SendEmailPolicyHook` | `inbound.live`, template allowlist support-* |
| C.4 | `McpAuditHook` | fase `tool.<name>` em audit + `process_events` quando correlation presente |
| C.5 | `sdk-hooks.jsonl` opcional | espelhar lab 11 para diff de harness |

**P:** Epic A  
**DoD:** harness dry-run deny refund em hook e gate; send_email bloqueado sem `live=true` em teste.

---

### Epic D — Observabilidade LLM (tokens, cache, custo)

**Objetivo:** Paridade `run-case.ts` turn rows + `lib/observability/cost.mjs`.

| ID | Entrega | Detalhe |
|----|---------|---------|
| D.1 | `ModelCatalog` | ler `../11-lab/.../config/models.json` |
| D.2 | `TurnUsageCollector` | extrair usage de `ChatResponse` metadata por turn |
| D.3 | `CostEstimator` | tiers Haiku >100k prompt |
| D.4 | `CaseReportWriter` | preencher `turn_usage`, totais cache |
| D.5 | Spike cache_control | se Spring AI não expuser: POC `anthropic-java` só no system estável |

**P:** Epic B (router também emite turns)  
**DoD:** relatório JSON de caso contém campos cache; unit test custo com fixture usage.

---

### Epic E — MCP `send_email` e inbox replies

**Objetivo:** Paridade templates + `email_replies`.

| ID | Entrega | Detalhe |
|----|---------|---------|
| E.1 | `TriageBriefBuilder` | carregar thread `email_replies`, foco último |
| E.2 | Port templates | subjects/bodies do lab 11 |
| E.3 | `SendEmailService` | persist reply, idempotência por `(email_id, template, hash)` |
| E.4 | `EcommerceMcpTools.send_email` | delegar ao serviço real |
| E.5 | Flyway se necessário | alinhar schema `email_replies` |

**P:** Epic C (policy hook)  
**DoD:** router E2E manual: `send_email` grava reply; brief inclui histórico.

---

### Epic F — Harness e qualidade

**Objetivo:** Paridade `lib/eval/run-harness.mjs`.

| ID | Entrega | Detalhe |
|----|---------|---------|
| F.1 | `AccuracyHarnessIT` | profile `live-llm`, `@Disabled` default CI |
| F.2 | Agregação usage no harness JSON | cache totals |
| F.3 | CI `mvn verify` | sem API key; IT live manual/nightly |
| F.4 | `ModelReliabilityStore` | JSONL ou tabela obs; inputs de falhas parser/intent |

**P:** Epic D, E parcial  
**DoD:** `HARNESS_DRY_RUN=1 --harness` score ≥ limiar lab 11 em unit; live documentado no README.

---

### Epic G — Orquestração subagents (CCAR D1)

**Objetivo:** Paridade `.claude/agents` + `CLAUDE.md` (coordenador).

| ID | Entrega | Detalhe |
|----|---------|---------|
| G.1 | `resources/prompts/agents/*.md` | cópia controlada do lab 11 |
| G.2 | `SubagentRunner` | mini-loop com `AgentProfile` restrito |
| G.3 | `CaseOrchestrator` | intake → paralelo lookup/payment → lead decide refund |
| G.4 | Flag `acme.lab.orchestrated-case` | default false; CLI opt-in |
| G.5 | Testes contrato | subagent nunca recebe `process_refund` na factory |

**P:** Epic A, D  
**DoD:** `--case` com flag orchestrated produz mesmo outcome que monolítico nos 3 casos refs.

**Prioridade:** P2 (estudo/certificação); produção inbox não depende.

---

### Epic H — Hardening e documentação

| ID | Entrega | Status |
|----|---------|--------|
| H.1 | Atualizar `MIGRATION-PLAN.md` com links a este doc | feito |
| H.2 | `docs/ADR/` — ADR-001…005 | feito |
| H.3 | README: env vars, modos triage, approve refund | feito |
| H.4 | CI `mvn verify` (`lab13-maven-verify.yml`) | feito |

---

## 6. Sequência recomendada (waves)

```text
Wave 1 (fundação):     A → C (paralelo parcial) → B
Wave 2 (observabilidade): D
Wave 3 (produto inbox):   E
Wave 4 (qualidade):       F
Wave 5 (CCAR):            G
Wave 6:                   H contínuo
```

**Caminho crítico:** A → B → D → F (produção + custo + harness).

---

## 7. Decisões de arquitetura (ADRs resumidas)

| # | Decisão | Alternativa rejeitada | Motivo |
|---|---------|----------------------|--------|
| ADR-001 | Loop manual `ToolCallingManager` | `ChatClient` auto-advisor | HITL, histórico, hooks entre turns |
| ADR-002 | Módulo `agent-core` | Tudo em `app` | Consumer + testes sem boot jar pesado |
| ADR-003 | Permissions YAML em repo 13 | Parser de `settings.json` | Sem runtime Claude Code; explícito para Java |
| ADR-004 | Config/política no lab 11 | Duplicar JSON | Uma fonte; menos drift |
| ADR-005 | Subagents opcionais (Epic G) | Obrigatório dia 1 | Inbox já cobre fluxo com lead/router |

---

## 8. Estratégia de testes

| Camada | O quê |
|--------|--------|
| Unit | `ToolPermissionPolicy`, `CostEstimator`, `LeadHistoryCompactor`, hooks com mocks |
| Contrato | Nomes tools MCP = allowlist YAML |
| Component | `ToolLoopEngine` com `ChatModel` fake / WireMock |
| Integração | Kafka + Postgres Testcontainers (inbox); MCP in-process |
| Live LLM | Profile `live-llm`, casos 10001–10005, não no CI default |

**Padrão:** cada hook e policy com teste que prova **deny** antes de chamar delegate MCP.

---

## 9. Riscos e mitigação

| Risco | Impacto | Mitigação |
|-------|---------|-----------|
| Spring AI não expõe cache usage | Custo incompleto | Spike D.5; fallback metadata raw |
| Histórico Anthropic quebra após compactação agressiva | Loop falha | Manter compactor atual; Epic futuro “prune middle” com testes integridade |
| Drift lab 11 / 13 | Harness falso verde | Paths relativos + check CI que arquivos existem |
| `app` ↔ `consumer` acoplamento | Refactor caro | Epic A.5 extrai `agent-core` |
| MCP stdio flake | Flaky IT | MCP Java in-process nos testes |

---

## 10. Métricas de progresso

| Métrica | Meta |
|---------|------|
| % fases inbox em `process_events` | 12/12 |
| Gaps `MIGRATION-PLAN` fechados | 0 unchecked em fases 3–5 |
| Cobertura hooks/policy | 100% branches deny allow |
| Harness dry-run casos ref | 3/3 pass |
| Paridade router vs Node (tools deny list) | checklist manual 1 página |

---

## 11. Checklist de paridade lab 11 (rápido)

- [x] `ToolPermissionPolicy` roles lead/router/subagent (Epic A — Wave 1)
- [x] `RouterTriageEngine` multi-turn + maxTurns (Epic B)
- [x] `TurnUsageCollector` + cache fields (Epic D)
- [x] `CostEstimator` + `models.json` (Epic D)
- [x] `SendEmailPolicyHook` (Epic C); [x] `send_email` MCP Java + file outbox (Epic E parcial — sem Cloudflare/wrangler)
- [x] `TriageBrief` + `email_replies` (Epic E)
- [x] `ModelReliabilityStore` + harness append + `AccuracyHarnessIT` (`live-llm`)
- [x] `CaseOrchestrator` + `SubagentRunner` + `--orchestrated` (Epic G)
- [x] CI `mvn verify` (workflow `lab13-maven-verify.yml`)
- [x] Epic H — `MIGRATION-PLAN`, ADRs, README env/triage/HITL, `DEBUGGING.md`

---

## 12. Referências internas

- `docs/MIGRATION-PLAN.md` — fases e equivalência lab 11
- `docs/DEBUGGING.md` — execução e correlação de logs
- `docs/ADR/README.md` — decisões arquiteturais
- `../11-lab-agent-workflow-ecommerce/docs/architecture.md` — fases inbox 1–12
- `../11-lab-agent-workflow-ecommerce/docs/study/study-map.md` — domínios CCAR