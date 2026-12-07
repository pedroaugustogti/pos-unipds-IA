# 4.5 — Isolamento de causa raiz em logs e traces

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.5**
> Fonte: Exam Guide v1.1 + docs Anthropic (tool use, prompt engineering, *Reduce hallucinations*)

## Objetivo de aprendizado

A partir de **logs/traces**, isolar se a falha vem de **prompt**, **retrieval**, **alucinação**, **tool/subagente** ou **mismatch de modelo**, e especificar a **correção na camada certa**.

## O que a prova valida

- Seguir o **fluxo dos dados** (entrada → retrieval → contexto → modelo → tool → saída) e achar o **primeiro ponto de divergência**.
- Corrigir a **causa**, não o sintoma na saída final.
- Distinguir **alucinação** (informação estava disponível e foi ignorada/inventada?) de **falha de retrieval** (a informação nunca chegou).

## Analogia

Encanamento: água suja na torneira. Antes de trocar a torneira, verifique caixa d'água, cano e registro. O trace é a planta hidráulica.

## Conceitos-chave

### Árvore de decisão (o que olhar no trace)

```
Resposta errada?
├─ Contexto enviado ao modelo continha a informação correta?
│   ├─ NÃO → retrieval (query ruim, chunk errado, filtro, índice defasado, top-k)
│   └─ SIM → o modelo usou?
│        ├─ Ignorou/contradisse → prompt (instrução ambígua, conflito, posição) ou modelo inadequado
│        └─ Inventou além da fonte → alucinação (falta grounding/"não sei"/citação)
├─ Tool chamada?
│   ├─ Tool errada / args errados → descrição de tool, schema, ambiguidade, muitos tools
│   ├─ Tool retornou erro/dado ruim e agente seguiu → tratamento de erro, resultado não validado
│   └─ Subagente: brief incompleto / contexto não passado / resultado resumido perdeu fato
└─ Padrão só em certo tier/versão/tarefa de raciocínio longo → mismatch de modelo
```

### Causas × evidência × correção

| Causa | Evidência no trace | Correção na camada certa |
|-------|--------------------|--------------------------|
| **Prompt** | Contexto correto presente; modelo ignora regra; instruções conflitantes; formato errado | Reescrever/priorizar instrução, exemplos, estrutura XML; **não** trocar de modelo antes |
| **Retrieval** | Chunks recuperados irrelevantes/ausentes; query reescrita ruim; documento desatualizado | Chunking, hybrid search, reranking, filtros/metadata, re-indexação |
| **Alucinação** | Afirmação sem suporte em nenhum chunk; citação inexistente | Exigir citações/quotes, permitir "não sei", verificação pós (groundedness check) |
| **Tool** | Nome/args incorretos; resposta de erro ignorada; side effect duplicado | Melhorar descrição/schema, validação, idempotência, tratamento de erro |
| **Subagente** | Brief omitiu restrição; síntese perdeu dado; contexto não propagado | Brief estruturado, contrato de retorno, passar fatos críticos explicitamente |
| **Mismatch de modelo** | Mesmo prompt/contexto ok, falha consistente em raciocínio/long-context/idioma; melhora ao subir tier | Escolher tier/effort adequado ([2.1](../../02-models-prompting-context/conteudo/21-selecao-tier-modelo.md)); só depois de eliminar as outras causas |

### Instrumentação mínima para ser diagnosticável

- `trace_id` por requisição propagado a subagentes e tools.
- Registrar: **prompt final montado** (versão), **chunks recuperados + scores**, **tool calls (nome, args, resultado, latência)**, **stop_reason**, **usage** (tokens, cache), **model id** (versão pinada).
- Redigir PII antes de persistir (ver [5.5](../../05-governance-safety-risk/conteudo/55-controles-conformidade.md)).

### Heurística de ablação

Reproduzir o caso falho **alterando uma camada por vez**:

1. Injetar manualmente o chunk correto no contexto → se passa, o problema era **retrieval**.
2. Manter contexto, reescrever instrução → se passa, **prompt**.
3. Manter ambos, subir tier → se só então passa, **modelo**.

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Trocar para modelo maior" como 1ª resposta | Mascara retrieval/prompt; custo sem diagnóstico |
| "Adicionar 'não alucine' ao system prompt" | Instrução genérica; se o chunk não chegou, o modelo não tinha como acertar |
| "Aumentar top-k / janela de contexto" quando o chunk certo já estava presente | Contexto correto não foi o problema; pode piorar (ruído) |
| "Corrigir o texto da resposta no output (post-process)" | Sintoma, não causa |
| "Culpar subagente" sem ver o brief | Frequentemente o orquestrador omitiu restrição |
| Tratar toda resposta sem suporte como "retrieval" | Se o dado estava no contexto e foi ignorado, é prompt/modelo |

## Exemplo corporativo

**Distribuidora — chatbot de política comercial.** Cliente recebeu desconto "de 15%" inexistente.

Trace: query reescrita → `"desconto distribuidores"`; top-3 chunks de **tabela de 2023** (versão antiga); documento 2025 não indexado; resposta cita a tabela antiga fielmente.

Diagnóstico: **retrieval/indexação defasada** (não alucinação, não prompt). Correção: pipeline de re-indexação com versionamento + filtro `valid_until`; caso adicionado ao set de regressão; métrica de **frescor** dos chunks.

## Snippets

Classificador de triagem a partir de um trace estruturado (versão executável em [`../exemplos/trace_triage.py`](../exemplos/trace_triage.py)):

```python
def triage(trace: dict) -> str:
    gold = set(trace["gold_fact_ids"])
    retrieved = {c["fact_id"] for c in trace["retrieved"]}
    if gold and not (gold & retrieved):
        return "retrieval"
    if any(t["status"] == "error" and t.get("agent_continued") for t in trace["tool_calls"]):
        return "tool_error_handling"
    if trace["answer_claims_unsupported"]:
        return "hallucination" if gold & retrieved else "retrieval"
    if gold & retrieved and not trace["answer_uses_gold"]:
        return "prompt_or_model"
    return "unknown"
```

## Checklist

- [ ] Percorrer a árvore de decisão num trace fictício
- [ ] Distinguir retrieval vs alucinação vs prompt com evidência
- [ ] Aplicar ablação (uma camada por vez)
- [ ] Listar os campos mínimos de um trace diagnosticável

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 4.4](./44-design-experimental.md) · [→ 4.6](./46-custo-latencia.md)
- Exemplo: [`../exemplos/trace_triage.py`](../exemplos/trace_triage.py) · [`../exemplos/traces/`](../exemplos/traces/)
- D3: [3.4 Instrumentação](../../03-integration/conteudo/34-instrumentacao-monitoramento.md) · [3.5 Retrieval](../../03-integration/conteudo/35-arquitetura-retrieval.md)
