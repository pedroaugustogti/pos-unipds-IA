# Padrões GoF no lab 13 (Java)

Referência rápida: onde o código **já usa** ou **deve usar** padrões clássicos, com objetos tipados em vez de `Map<String,Object>` no domínio.

| Padrão | Onde | Papel |
|--------|------|--------|
| **Command** | `LabCommand`, `LabCommandDispatcher` | Um comando CLI por classe; dispatcher desacoplado dos runners |
| **Strategy** | `InboxTriageStrategy` (+ router / lead / stub), `ToolPermissionPolicy` por `AgentRole` | Troca de algoritmo de triage e de permissão de tools sem `switch` espalhado |
| **Factory Method / Abstract Factory** | `ToolCallbackFactory.forRole` | Monta callbacks MCP conforme papel (router, lead, subagent) |
| **Builder** | `DimensionScores.Builder`, `RouterTriageRouteBuilder`, `CaseReportAssembler` | Montagem imutável de estruturas compostas |
| **Facade** | `CaseRunner`, `ConsumeTriageService`, `ToolLoopEngine` | API simples sobre subsistemas (caseflow, inbox, LLM loop) |
| **Template Method** | `ToolLoopEngine` (turno LLM → tools → repete) | Esqueleto fixo do loop; detalhes em hooks/policy |
| **Chain of Responsibility** | `ToolHookChain`, `ToolInvocationTraceHook`, `SendEmailPolicyHook`, `RefundPreToolHook` | Pré/pós-tool em cadeia; trace no router e lead |
| **Adapter** | `TriageDocumentSerde`, `ReliabilityTriageBriefMapper`, `HarnessReliabilityRecorder`, `CaseReportSerializer` | Traduz entre JSON/JPA/domínio e scorecard |
| **Composite** | `CaseOrchestrator` (lead + subagents) | Orquestra fluxos compostos |
| **State** | `EmailAttendanceStateMachine`, `EmailAttendanceCoordinator` | Transições `PENDING` → `IN_PROCESS` → `RESOLVED` \| `CANCELLED` |
| **Observer** | `InboxPipelineEventService` + `InboxPipelineEventListener` | Log e JDBC desacoplados; payload `sealed` tipado |
| **Memento** | `TriageMemento`, `TriageMementoCaretaker` | `prior_triage` no brief em retry/redelivery Kafka |

## Objetos tipados vs `Map`

| Camada | Regra |
|--------|--------|
| **Domínio** (`inbox.domain.triage.*`, `caseflow.report.*`, `eval.reliability.*`) | Records imutáveis; sem `Map` genérico |
| **Persistência / eventos** | `Map` ou JSON só na **borda** (`EmailTriageRunEntity.brief`, `ProcessEventWriter`) via `TriageDocumentSerde` / `PipelineEventPayloadSerde` |
| **Prompt LLM** | `TriageBrief.compactForModel()` serializado com Jackson (DTO explícito) |

## IA / agentes

- **Ports tipados** (`ReliabilityTriageBrief`) evitam que o scorer dependa do módulo inbox e reduzem alucinação de chaves em refactors.
- **Evidência por enum** (`ReliabilityEvidence` + `ReliabilityDimension`) mantém scorecard alinhado ao `config/model-reliability.json`.
- **Strategy de triage** deixa explícito o modo (`ACME_INBOX_TRIAGE_MODE`) para testes e documentação.

## Próximos candidatos

- Tipar respostas MCP (`EcommerceMcpTools`) com DTOs na borda Spring AI.
- Testcontainers inbox pipeline (IT habilitado quando Docker disponível).

Convenções Clean Code / Fowler: [CLEAN-CODE.md](./CLEAN-CODE.md).