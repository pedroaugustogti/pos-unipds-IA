# Coverage map before Task (lead)

Lead owns **breadth**. Subagents only cover what you assign.
Use skill `subagent-brief` for each spawned `Task` prompt.

## Rule

1. Write a coverage map from the **user question** (no Task yet)
2. Drop frentes the query did not ask for
3. One frente → one `Task` (skill `subagent-brief`) + non-overlapping OUT OF SCOPE
4. Gap check: empty cells → `AskUser` or another Task — never blame the worker

## Worked example — support ticket

**User:** “Pedido ORD-88421 Wireless Hub veio quebrado — posso reembolsar $129? E o tracking diz que não chegou.”

### Coverage map (lead — before spawn)

| # | Frente | Precisa? | Owner | Resource |
|---|--------|----------|-------|----------|
| 1 | Order / amount / HITL (> $100) | sim | `billing-triage` | ORD-88421 |
| 2 | Shipping / delivery proof | sim | (shipping agent ou lead + MCP) | ORD-88421 |
| 3 | Competitor pricing / web | **não** | — | — |
| 4 | Policy prose / legal brief | só se 1+2 ok e ainda dúbio | lead | — |
| 5 | `process_refund` | só após HITL/policy | **lead** + gate | — |
| 6 | Síntese ao user | sim | **lead** | — |

Só **1** e **2** sobem como `Task` neste turn. **3** fora do mapa → não spawnar.
`billing-triage` sozinho ≠ resposta completa (car makers ≠ economy).

### Depois dos summaries

Lead preenche o mapa → responde. Célula vazia = “ainda não verificado”, não “subagent errou”.
