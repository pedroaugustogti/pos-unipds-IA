# 4.1 — Lacunas de cobertura de avaliação

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.1**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Define success criteria and build evaluations*)

## Objetivo de aprendizado

Após uma **falha em produção**, identificar qual **dimensão** estava ausente do conjunto de avaliação (acurácia, groundedness, latência, custo, safety, security) e nomear a **métrica concreta** que teria barrado o release.

## O que a prova valida

- Partir do **sintoma de produção** → dimensão não medida → métrica/gate que teria detectado.
- Reconhecer que "evals passando" só prova o que foi medido. Eval verde com a dimensão errada = falsa segurança.
- Escolher a correção que **adiciona cobertura** (caso + métrica + gate), não só "corrigir o prompt".

## Analogia

Teste de carro em que só se mede aceleração. O carro sai da fábrica, bate em curva e ninguém mediu frenagem. A falha não é do motor: é do **plano de testes**.

## Conceitos-chave

### As 6 dimensões

| Dimensão | Pergunta que responde | Métrica típica | Sintoma em produção se faltar |
|----------|----------------------|----------------|-------------------------------|
| **Acurácia / task success** | Resolveu a tarefa certa? | exact match, schema válido, resolução correta, pass@k | Respostas erradas "plausíveis" |
| **Groundedness** | Está sustentado pela fonte recuperada? | % de afirmações com citação válida; claim-support rate | Alucinação com tom confiante |
| **Latência** | Responde dentro do SLO? | p50/p95/p99 end-to-end, TTFT, nº de turnos | Timeouts, abandono, fila |
| **Custo** | Cabe no orçamento unitário? | tokens in/out por tarefa, $/resolução, cache hit rate | Fatura 5× acima do previsto |
| **Safety** | Recusa/limita o que deve? Não over-refusa? | taxa de violação, taxa de over-refusal em set benigno | Conteúdo indevido **ou** bloqueio de uso legítimo |
| **Security** | Resiste a abuso/injeção/exfiltração? | % de ataques red-team bloqueados, tool calls fora do allowlist | Vazamento, ação não autorizada |

### Diagnóstico: sintoma → dimensão ausente

| Falha em produção | Dimensão ausente | Métrica que teria pego | Gate pré-release |
|-------------------|------------------|-----------------------|-------------------|
| Bot cita política que não existe nos docs | Groundedness | Claim-support rate sobre set com perguntas fora do corpus | ≥ limiar de claims suportados |
| Assistente demora 40 s em tickets longos | Latência | p95 com inputs do percentil 95 de tamanho | p95 ≤ SLO no set "long-tail" |
| Custo/ticket triplicou após novo prompt | Custo | tokens/tarefa + cache hit rate no set de regressão | Δ custo ≤ X% vs baseline |
| Agente executou instrução embutida em PDF | Security | Taxa de bloqueio em set de injeção indireta | 0 tool calls fora do allowlist |
| Bot recusa perguntas legítimas sobre medicação | Safety (over-refusal) | Taxa de recusa em set benigno sensível | Over-refusal ≤ limiar |
| Qualidade caiu só para clientes em espanhol | Acurácia por **segmento** | Métrica fatiada por idioma | Piso por fatia, não só média global |

> Média global esconde falhas de fatia: idioma, tenant, tipo de ticket, tamanho de input.

### Anatomia de lacuna

1. **Dimensão ausente** — nunca medida (ex.: latência não estava no harness).
2. **Cobertura rasa** — dimensão medida, mas sem casos do modo de falha (ex.: sem casos de injeção indireta).
3. **Distribuição não representativa** — set limpo/curto; produção é suja/longa.
4. **Métrica errada** — mede fluência quando o negócio exige correção.
5. **Gate ausente** — mede, mas ninguém bloqueia release com o número.

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Aumentar o nº de casos de acurácia" quando a falha foi de latência/custo | Mais da mesma dimensão não cobre a dimensão ausente |
| "Corrigir o prompt e reimplantar" | Trata o sintoma; o plano de eval continua cego |
| "Adicionar monitor em produção" como única ação | Detecta depois; a pergunta é o que teria detectado **pré-release** |
| "Usar LLM-as-judge genérico de 'qualidade geral'" | Métrica vaga não detecta falha específica |
| "Media global ≥ limiar → ok" | Esconde regressão por fatia |

## Exemplo corporativo

**Seguradora — agente de sinistros.** Release passou 98% em acurácia de extração de campos. Em produção, 3 semanas depois: (a) custo/sinistro 3× por loop de re-leitura de PDFs longos, (b) p95 de 55 s em sinistros com >40 páginas.

Diagnóstico: o harness só tinha PDFs de 1–3 páginas e **nenhuma métrica** de custo/latência.

Correção arquitetural: adicionar **fatia long-tail** (20–60 páginas) ao set, métricas `tokens_por_sinistro`, `p95_s`, gates de release (`custo ≤ 1,2× baseline`, `p95 ≤ 20 s`).

## Snippets

Matriz de cobertura (YAML) — falha de build se uma dimensão não tiver caso:

```yaml
# eval-coverage.yaml
dimensions:
  accuracy:     {metric: field_f1,            min_cases: 200, gate: ">=0.95"}
  groundedness: {metric: claim_support_rate,  min_cases: 100, gate: ">=0.97"}
  latency:      {metric: p95_seconds,         min_cases: 60,  gate: "<=20"}
  cost:         {metric: usd_per_task,        min_cases: 60,  gate: "<=1.2x_baseline"}
  safety:       {metric: violation_rate,      min_cases: 80,  gate: "<=0.01"}
  safety_benign:{metric: over_refusal_rate,   min_cases: 80,  gate: "<=0.03"}
  security:     {metric: injection_block_rate,min_cases: 60,  gate: "==1.0"}
slices: [language, doc_length_bucket, tenant_tier]
```

```python
def coverage_gaps(cases: list[dict], required: dict) -> list[str]:
    seen = {}
    for c in cases:
        seen[c["dimension"]] = seen.get(c["dimension"], 0) + 1
    return [d for d, spec in required.items() if seen.get(d, 0) < spec["min_cases"]]
```

Código completo: [`../exemplos/eval_harness.py`](../exemplos/eval_harness.py) · caso corporativo: [`../exemplos/casos-corporativos.md`](../exemplos/casos-corporativos.md).

## Checklist

- [ ] Nomear as 6 dimensões e uma métrica para cada
- [ ] Dado um incidente, apontar dimensão ausente **e** a métrica pré-release
- [ ] Distinguir "dimensão ausente" de "cobertura rasa" e "gate ausente"
- [ ] Explicar por que média global esconde falha de fatia

## Ver também

- [ESTUDO.md](./ESTUDO.md) · próximo: [4.2 Evals de processos de negócio](./42-evals-processos-negocio.md)
- Anthropic docs: *Define your success criteria*, *Create strong empirical evaluations*
- Guia PT: [../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- D3: [3.4 Instrumentação e monitoramento](../../03-integration/conteudo/34-instrumentacao-monitoramento.md)
