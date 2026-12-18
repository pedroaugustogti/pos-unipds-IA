# Clean Code / Refactoring (lab 13)

Princípios aplicados nos módulos Java, alinhados a **Robert C. Martin** (Clean Code) e **Martin Fowler** (Refactoring, POEAA).

## Nomes e funções

- **Intenção revelada**: `CaseReportAssembler`, `ReliabilityTriageBrief`, `TriageDocument` em vez de mapas genéricos.
- **Funções pequenas**: montagem de JSON (`CaseReportAssembler`) separada de I/O (`CaseReportSerializer`).
- **Um nível de abstração por método**: `ConsumeTriageService` orquestra; strategies executam triage.

## Objetos e fronteiras (Fowler — DTO / bounded context)

| Interior | Borda |
|----------|--------|
| Records de domínio (`caseflow.report.*`, `inbox.domain.triage.*`) | Arquivo JSON, `jsonb`, eventos com `Map` pontual |
| `CaseRunReport` (runtime) | `CaseReportDocument` (contrato com harness / `AccuracyScorer`) |

Evitar **Primitive Obsession**: IDs e métricas em records, não `Map<String,Object>`.

## SOLID (Martin)

- **SRP**: um motivo para mudar — ex. `CaseReportSerializer` só grava; `CaseReportAssembler` só monta.
- **OCP**: novo modo de triage = nova `InboxTriageStrategy`, sem editar `ConsumeTriageService`.
- **DIP**: `CaseReportPublisher` depende de `CaseReportSerializer`, não de detalhes de `ObjectMapper` + paths.

## Refatorações nomeadas (Fowler)

| Refactoring | Onde |
|-------------|------|
| **Extract Class** | `caseflow.report.*` extraído de `CaseReportWriter` |
| **Replace Data Value with Object** | triage brief → `TriageDocument` |
| **Introduce Parameter Object** | `ReliabilityTriageBrief`, `CaseRunReport` |
| **Memento** | `TriageMemento` + `TriageMementoCaretaker` — histórico auditável sem mutar run anterior |
| **Replace Conditional with Polymorphism** | `InboxTriageStrategy` |
| **Replace Conditional with Polymorphism** | `EmailAttendanceStateMachine` (fim do `switch` em `ConsumeTriageService`) |

## Testes

- Testes de montagem (`CaseReportAssemblerTest`, `RouterReliabilityScorerTest`) fixam contrato JSON sem LLM.
- Preferir testar **comportamento** e forma do documento, não implementação interna de maps.

## Módulos

- Dependência **para dentro**: `inbox-consumer` → `caseflow` → `agent-core`; `model-reliability` sem depender de inbox.
- **Adapter** na fronteira entre módulos (`ReliabilityTriageBriefMapper`, `TriageDocumentSerde`).

Ver também [DESIGN-PATTERNS.md](./DESIGN-PATTERNS.md).