# 4.4 — Design experimental para comparação de configuração

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.4**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Create strong empirical evaluations*)

## Objetivo de aprendizado

Comparar **prompts/modelos/configurações** com um experimento **justo**, escolhendo o **nº de trials por caso** e o **tamanho de amostra** sob um **orçamento de custo**, e concluir só o que a evidência sustenta.

## O que a prova valida

- **Mudar uma variável por vez** (ou fatorial explícito); mesmos casos, mesmo judge, mesmos parâmetros.
- **Variância do modelo**: output é estocástico → **múltiplos trials por caso** quando a decisão é apertada.
- **Comparação pareada** (mesmos casos nos dois braços) > amostras independentes.
- Equilibrar **mais casos** (cobertura) vs **mais trials** (ruído por caso) dentro do orçamento.
- Reportar **intervalo de confiança**/diferença, não só média.

## Analogia

Comparar dois remédios: mesma população, mesma dose, avaliador cego, mais de uma medição por paciente. Dar o remédio A para pacientes leves e B para graves não diz nada.

## Conceitos-chave

### Checklist de justiça (A/B de prompts/modelos)

| Fator | Fazer | Erro comum |
|-------|-------|------------|
| Casos | Mesmo set, **pareado** | Sets diferentes por braço |
| Variável | Só a configuração testada muda | Mudar prompt **e** modelo juntos |
| Parâmetros | Temperature, max_tokens, ferramentas iguais | Temperatura distinta por braço |
| Judge | Mesmo judge/rubrica, versão pinada, **cego** à config | Judge sabe qual é o "novo" |
| Ordem | Randomizar ordem de execução/apresentação | Braço A sempre primeiro (efeito de cache/hora/posição) |
| Holdout | Decidir no **test**, não no tune | Escolher vencedor no set de iteração |
| Métricas | Pré-registradas **antes** de olhar resultados | Escolher a métrica que o novo ganha |
| Restrições | Piso de qualidade e SLO como gates | Vencer em custo reprovando em safety |

### Trials por caso

| Situação | Trials/caso | Razão |
|----------|-------------|-------|
| Saída determinística, temp = 0, grader por código | 1 (ou 2–3 para checar estabilidade) | Pouca variância |
| Temp > 0, métrica binária, diferença esperada pequena | 3–5+ | Reduzir ruído por caso |
| Agente multi-turn com tools | 3–5+ | Trajetórias divergem |
| Triagem inicial barata | 1 trial em muitos casos | Descartar candidatos ruins rápido |

Métricas por consistência: **pass@k** (ao menos 1 de k passa — capacidade) vs **pass^k** (todos k passam — confiabilidade). Para produção com side effects, **confiabilidade** (todos passam) importa mais.

### Orçamento: casos × trials × braços

```
custo_total ≈ n_casos × n_trials × n_braços × (custo_execução + custo_judge)
```

Estratégia em **funil** (sequential testing barato → caro):

1. **Triagem**: muitos candidatos × 30–50 casos × 1 trial, grader barato.
2. **Finalistas**: 2–3 candidatos × set completo × 3–5 trials.
3. **Confirmação**: vencedor vs baseline no **holdout** + fatias críticas.

Reduzir custo sem enviesar: **Message Batches API** (assíncrona, desconto no preço) para evals offline; **prompt caching** do prefixo fixo (system prompt + few-shots); judge menor **após calibrado**.

### Interpretar resultado

| Evidência | Conclusão correta |
|-----------|-------------------|
| Δ = +1,5 pp, IC 95% [−2, +5] | **Inconclusivo** — não trocar por isso |
| Δ = +4 pp, IC [+1,5, +6,5], piso por fatia ok | Melhoria suportada |
| Média melhor, uma fatia crítica pior | Não aprovar sem tratar a fatia |
| Vence só em 1 de 5 trials por caso | Ruído, não ganho |

IC simples: **bootstrap pareado** sobre os casos (reamostrar casos, não trials).

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Rodar cada config uma vez em 20 casos e escolher a maior média" | Sem trials/variância/IC; amostra pequena |
| "Comparar novo prompt no modelo B vs prompt antigo no modelo A" | Variáveis confundidas |
| "Aumentar casos de 100→1000 com 1 trial" quando o ruído é por caso | Pode ser trials, não casos, o gargalo — analisar fonte de variância |
| "Usar o set de tuning para declarar o vencedor" | Overfitting |
| "Pular o baseline para economizar" | Sem referência não há decisão |
| "Escolher a métrica depois de ver os dados" | p-hacking |

## Exemplo corporativo

**Varejo — assistente de catálogo.** Candidatos: prompt v2 em dois tiers de modelo. Orçamento de avaliação: US$ 400.

Plano: triagem (4 candidatos × 40 casos × 1 trial, grader por código) → 2 finalistas × 300 casos × 3 trials (judge calibrado + código) via Batches + cache do prefixo → confirmação no holdout de 150 casos. Resultado reportado com IC pareado e piso por categoria; a opção mais barata foi aprovada porque Δ qualidade ficou dentro de margem pré-definida (non-inferiority ≤ 1 pp) com economia de 40% em custo.

## Snippets

```python
import random, statistics as st

def paired_bootstrap_ci(a: list[float], b: list[float], n=5000, alpha=0.05):
    """a, b: score médio por caso (média dos trials), mesma ordem de casos."""
    diffs = [y - x for x, y in zip(a, b)]
    boots = []
    for _ in range(n):
        s = [random.choice(diffs) for _ in diffs]
        boots.append(st.fmean(s))
    boots.sort()
    return st.fmean(diffs), boots[int(alpha/2*n)], boots[int((1-alpha/2)*n)]
```

Plano de experimento:

```yaml
experiment: prompt_v2_vs_v1
hypothesis: "v2 melhora FCR >= 3pp sem piorar p95"
fixed: {temperature: 0.7, max_tokens: 1024, tools: [lookup_order, search_kb], judge: judge-v3@pinned}
arms: [v1_baseline, v2_candidate]
cases: {set: test, n: 300, paired: true}
trials_per_case: 3
primary_metric: resolution_rate
guardrails: {over_refusal_rate: "<=0.03", p95_seconds: "<=15"}
decision_rule: "ci95_low(delta) > 0 AND all guardrails pass AND slice_floor ok"
budget_usd: 400
```

Código executável: [`../exemplos/eval_harness.py`](../exemplos/eval_harness.py).

## Checklist

- [ ] Listar 5 fatores de um A/B justo
- [ ] Decidir trials/caso para 3 cenários e justificar
- [ ] Montar funil de orçamento (triagem → finalistas → holdout)
- [ ] Distinguir pass@k e pass^k e dizer quando usar cada um
- [ ] Concluir "inconclusivo" quando o IC cruza zero

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 4.3](./43-llm-as-judge.md) · [→ 4.5](./45-causa-raiz-logs.md)
- D2: [2.5 Cache breakpoints](../../02-models-prompting-context/conteudo/25-cache-breakpoints.md)
- Anthropic docs: *Batch processing*, *Prompt caching*, *Create strong empirical evaluations*
