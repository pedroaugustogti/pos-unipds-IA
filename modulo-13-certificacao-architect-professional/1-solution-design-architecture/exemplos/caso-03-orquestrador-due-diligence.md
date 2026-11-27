# Caso 03 — Orquestrador/subagentes em due diligence contratual

> CCAR-P · D1 · Skills 1.4 e 1.3 · [conteúdo](../conteudo/14-orquestrador-subagente.md)

## Contexto

Escritório de M&A analisa data room com ~300 contratos em 48 h. Perguntas: cláusulas de rescisão, change-of-control, indenização, PI. Saída: matriz de riscos para sócios.

## Escolha de padrão (1.3)

- Tarefa **parcialmente previsível** (categorias de risco fixas) mas volume alto → **workflow orchestrator-workers**: orquestrador define lotes e categorias; workers executam.
- Playbook de extração por categoria reutilizado em 3 operações → **Skill** `clause-extraction`.
- Não usar agentic aberto: processo é auditável, passos nomeados.

## Decomposição

| Subagente | Escopo | Tier | Tools |
|-----------|--------|------|-------|
| `rescisao` | Rescisão/denúncia | Sonnet | read_document |
| `change_of_control` | CoC, assignment | Sonnet | read_document |
| `indenizacao` | Limites e carve-outs | Sonnet | read_document |
| `pi` | Titularidade de PI | Sonnet | read_document |
| Orquestrador | Plano, dedupe, síntese, escalada | Opus | state store |

## Falhas e correções

| Falha | Ponto | Correção |
|-------|-------|----------|
| Cláusula contada 2× no relatório | Limite de tarefa | `scope_out` explícito + dedupe por `clause_id` em código |
| Orquestrador estourou contexto | Síntese | Workers devolvem JSON compacto, não texto |
| Worker 429 derrubou execução | Controle/erro | Retry com backoff; `partial` + `gaps` |
| Sócio questiona origem de achado | Observabilidade | `trace_id` + `doc_id` + página em cada finding |

## Código

```yaml
# brief-change-of-control.yaml
subtask_id: coc-batch-07
objective: "Identificar cláusulas de change-of-control e assignment"
scope_in:  ["contratos do lote 07"]
scope_out: ["rescisão por inadimplência (subtask rescisao-*)"]
tools: [read_document]
output_schema: schemas/finding.v1.json
limits: { max_turns: 8, timeout_s: 90 }
skills: [clause-extraction]
```

```python
# síntese determinística no orquestrador
from collections import defaultdict

def synthesize(results: list[dict]) -> dict:
    seen, findings, gaps, failed = set(), [], [], []
    for r in results:
        if r["status"] == "error":
            failed.append(r["subtask_id"]); continue
        gaps += r.get("gaps", [])
        for f in r["findings"]:
            if f["clause_id"] in seen:     # dedupe
                continue
            seen.add(f["clause_id"]); findings.append(f)
    by_risk = defaultdict(int)
    for f in findings:
        by_risk[f["risk"]] += 1            # agregados em código
    return {
        "findings": findings, "gaps": gaps, "counts": dict(by_risk),
        "needs_human": [f for f in findings if f["confidence"] == "low"] or bool(failed),
        "failed_subtasks": failed,
    }
```

```ts
// paralelismo só entre independentes; retry limitado
const batches = chunk(contracts, 20);
const results = await Promise.all(
  CATEGORIES.flatMap(cat => batches.map(b => runSub({ id: `${cat}-${b.id}`, cat, docs: b.docs, deps: [] })))
);
```

## Lições para a prova

- Falha de **síntese** → contrato de resultado estruturado + agregação em código, não "modelo maior".
- Falha de **limite de tarefa** → escopo disjunto e dedupe.
- Falha **silenciosa** é pior que erro: sempre `status` tipado e `gaps`.
- Custo multi-agente justificado por paralelismo e isolamento de contexto.
