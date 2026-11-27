# 1.4 — Decomposição orquestrador / subagente

> **CCAR-P · D1 Solution Design and Architecture · 1.4**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Multi-agent research system](https://www.anthropic.com/engineering/multi-agent-research-system) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Avaliar decomposições orquestrador/subagente em cargas multi-etapas contra **observabilidade** e **recuperação de erros**, identificando onde falham: **limites de tarefa**, **fluxo de controle** ou **síntese de resultados**.

## Conceitos-chave

### Papéis

| Papel | Responsabilidade | Não deve |
|-------|------------------|----------|
| **Orquestrador** | Planejar, delegar, rastrear estado, sintetizar, decidir retry/escalada | Executar trabalho pesado de domínio nem acumular todo o contexto dos subagentes |
| **Subagente** | Executar uma subtarefa com contexto isolado e tools mínimas; devolver resultado **compacto e estruturado** | Assumir que vê o histórico do orquestrador; devolver dump bruto |

Subagentes **não herdam** contexto automaticamente: o brief precisa conter objetivo, escopo, formato de saída, fontes/tools e critério de término.

### Onde falha (modelo mental de prova)

| Ponto de falha | Sintoma | Causa | Correção |
|----------------|---------|-------|----------|
| **Limite de tarefa** | Subagentes duplicam trabalho ou deixam lacunas | Subtarefas sobrepostas/vagas | Brief com escopo disjunto, exemplos e "fora de escopo" |
| **Fluxo de controle** | Loop infinito, orquestrador espera para sempre, ordem errada de dependências | Sem timeout/max turns; paralelismo em tarefas dependentes | Grafo de dependências explícito; timeouts; max turns; paralelizar só independentes |
| **Síntese** | Resposta final omite/contradiz subagentes; perde fontes | Resultados em prosa livre; contexto do orquestrador cheio | Contrato de saída (schema), campos `status/evidence/confidence`, reconciliação explícita de conflitos |
| **Recuperação de erro** | Uma falha derruba tudo, ou falha silenciosa vira dado "ok" | Erros engolidos; sem estado parcial | Resultado tipado (`ok/error/partial`), retry com limite, degradação graciosa, escalada humana |
| **Observabilidade** | Impossível dizer qual subagente errou | Sem trace id/correlação | `trace_id` + `subtask_id` por chamada; log de input/output/custo |

### Quando decompor (e quando não)

| Decomponha se… | Não decomponha se… |
|----------------|--------------------|
| Subtarefas **independentes** (paralelismo real) | Tarefa curta; 1 agente resolve |
| Contexto de pesquisa é volumoso e só o **resumo** importa | Subtarefas altamente acopladas que compartilham estado a cada passo |
| Tools/permissões diferentes por etapa (menor privilégio) | Custo de tokens multiplicado não é justificado |
| Tiers diferentes (Haiku nos workers, Opus no orquestrador) | Latência extra de coordenação supera ganho |

### Contrato de resultado do subagente

```json
{
  "subtask_id": "contract-clauses-03",
  "status": "ok | partial | error",
  "findings": [{ "claim": "...", "evidence": "doc.pdf p.4", "confidence": "high|med|low" }],
  "gaps": ["não encontrei cláusula de rescisão"],
  "error": null,
  "cost": { "input_tokens": 12400, "output_tokens": 900 }
}
```

### Recuperação de erros

| Tipo de erro | Estratégia |
|--------------|-----------|
| Transitório (429/timeout) | Retry com backoff + jitter, idempotência |
| Saída inválida | Reprompt com erro do validador (limite 1–2×) |
| Subtarefa impossível | Marcar `partial/gap`, seguir, reportar lacuna — **não** inventar |
| Falha sistemática | Circuit breaker; escalar para humano com estado preservado |
| Checkpoint | Persistir estado do plano para retomar sem refazer tudo |

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| "Passar o histórico completo a cada subagente" | Brief enxuto; contexto isolado é o ponto |
| "O orquestrador lê todo o output bruto dos workers" | Subagente devolve resumo estruturado |
| Paralelizar passos com dependência de dados | Sequenciar; paralelizar só independentes |
| "Se um subagente falhar, ignorar e responder" | Reportar lacuna ou escalar; falha silenciosa corrompe síntese |
| Resolver falha de síntese trocando modelo | Problema de contrato/estrutura, não de capacidade |
| Sem trace por subtarefa | Inobservável; impossível diagnosticar |
| Multi-agente para tarefa simples | Custo ≫ benefício |

## Exemplo corporativo

**Due diligence contratual (M&A).** Orquestrador (tier alto) recebe data room com 300 contratos. Plano: 1 subagente por **categoria de risco** (rescisão, change-of-control, indenização, PI), cada um com tools read-only e tier médio, devolvendo JSON com `findings/gaps`. Orquestrador **sintetiza** tabela de riscos, marca conflitos entre subagentes, calcula agregados **em código** e abre revisão jurídica nos itens `confidence=low`.

Falha observada: subagentes de "rescisão" e "change-of-control" extraíam a mesma cláusula (limite de tarefa vago) e o relatório final contava risco em dobro → corrigir com escopo disjunto e dedupe por `clause_id` no código.

## Snippet de código

Orquestrador com resultados tipados e retry (TypeScript):

```ts
type SubResult =
  | { status: "ok"; subtaskId: string; findings: Finding[]; gaps: string[] }
  | { status: "partial"; subtaskId: string; findings: Finding[]; gaps: string[] }
  | { status: "error"; subtaskId: string; error: string; retryable: boolean };

async function runSub(task: SubTask, attempt = 0): Promise<SubResult> {
  try {
    const r = await callSubagent(task, { timeoutMs: 60_000, maxTurns: 8 });
    return validate(r); // zod/JSON schema; lança se inválido
  } catch (e: any) {
    if (attempt < 2 && isTransient(e)) {
      await sleep(2 ** attempt * 500 + Math.random() * 250);
      return runSub(task, attempt + 1);
    }
    return { status: "error", subtaskId: task.id, error: String(e), retryable: false };
  }
}

export async function orchestrate(plan: SubTask[]) {
  const results = await Promise.all(plan.filter(t => t.deps.length === 0).map(t => runSub(t)));
  const failed = results.filter(r => r.status === "error");
  const report = synthesize(results);            // dedupe + agregados em código
  if (failed.length) report.escalate = { reason: "subtask_failed", ids: failed.map(f => f.subtaskId) };
  return report;
}
```

Brief de subagente (YAML):

```yaml
subtask_id: contract-clauses-03
objective: "Extrair cláusulas de change-of-control"
scope_in: ["contratos comerciais > R$ 1M"]
scope_out: ["rescisão por inadimplência (subtask-02)"]
tools: [read_document, search_index]       # read-only
output_schema: schemas/finding.v1.json
stop_when: "todos os contratos do lote processados ou 8 turnos"
```

## Checklist

- [ ] Subtarefas com escopo disjunto e critério de término
- [ ] Subagente devolve schema compacto (não dump)
- [ ] Paralelismo só entre tarefas independentes
- [ ] Erros tipados: retry, parcial, escalada — nunca silenciosos
- [ ] `trace_id`/`subtask_id` e custo por chamada
- [ ] Síntese com dedupe e agregados feitos em código
- [ ] Justifiquei custo extra de multi-agente

## Ver também

- [1.3](./13-selecao-padrao-arquitetural.md) · [ESTUDO.md](./ESTUDO.md) · [1.5](./15-decisoes-orientadas-valor.md)
- Subagentes em Claude Code (modulo-12): [`../../../modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/`](../../../modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/)
- [Subagents — Claude Code docs](https://docs.anthropic.com/en/docs/claude-code/sub-agents)
