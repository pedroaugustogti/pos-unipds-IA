# Casos corporativos — D4 Evaluation, Testing, and Optimization

Cada caso: **cenário → diagnóstico → decisão → artefato → armadilha de prova**. Nomes fictícios.

---

## Caso 1 — Seguradora: eval verde, produção cara e lenta (4.1)

| | |
|---|---|
| Cenário | Agente de sinistros com 98% de acurácia de extração; 3 semanas depois, custo/sinistro 3× e p95 de 55 s |
| Lacuna | Dimensões **custo** e **latência** ausentes; set só com PDFs de 1–3 páginas (cobertura rasa) |
| Decisão | Adicionar fatia long-tail (20–60 págs), métricas `usd_per_claim` e `p95_s`, gates de release |
| Artefato | `eval-coverage.yaml` em [41](../conteudo/41-lacunas-avaliacao.md); harness [`eval_harness.py`](./eval_harness.py) |
| Armadilha | "Adicionar mais casos de extração" — mais da mesma dimensão não pega a ausente |

## Caso 2 — Banco: contestação de cartão, outcome → critério (4.2)

| | |
|---|---|
| Outcome | Reduzir tempo de resolução sem aumentar fraude aceita |
| Critérios | precisão ≥ 94%; **falso-aprovado ≤ 0,5% (restrição dura)**; mediana ≤ 2 min |
| Métodos | código (categoria, JSON) + judge (justificativa) + humano (5% calibra; 100% dos aprovados de valor alto) |
| Sets | 600 tune · 300 test congelados por hash · 40 regressão de incidentes |
| Decisão | Troca de modelo só se holdout passa **todos** os critérios e nenhuma fatia < piso |
| Armadilha | Usar as mesmas conversas para ajustar prompt e liberar release |

## Caso 3 — Telecom: judge premia resumo longo (4.3)

| | |
|---|---|
| Sintoma | Judge dá nota alta a resumos longos; humanos preferem concisos com 5 campos |
| Diagnóstico | Bias de **verbosidade** (corr. nota × tokens = 0,71) + rubrica genérica |
| Correção | Rubrica por checklist ([`judge-rubric.yaml`](./judge-rubric.yaml)); judge de família diferente; versão pinada; 150 casos com 2 humanos; âncoras semanais |
| Teste de posição | Pares avaliados nas duas ordens; vitória só se consistente |
| Armadilha | "Trocar por um judge maior" sem calibrar |

## Caso 4 — Varejo: A/B de prompt sob orçamento de US$ 400 (4.4)

| | |
|---|---|
| Funil | 4 candidatos × 40 casos × 1 trial (grader por código) → 2 finalistas × 300 × 3 trials → holdout 150 |
| Redução de custo | Batches API para offline, cache do prefixo (system + few-shots), judge menor depois de calibrado |
| Decisão | Opção mais barata aprovada por **non-inferiority** (≤ 1 pp pior) com −40% de custo |
| Armadilha | Rodar 1 vez em 20 casos e escolher a maior média |

## Caso 5 — Distribuidora: desconto inexistente (4.5)

| | |
|---|---|
| Trace | Query reescrita pobre → top-3 da **tabela de 2023**; doc 2025 não indexado; resposta fiel à tabela antiga |
| Causa raiz | **Retrieval/indexação defasada** (não alucinação, não prompt) |
| Correção | Reindex com versionamento + filtro `valid_until` + métrica de frescor + caso de regressão |
| Artefato | [`trace_triage.py`](./trace_triage.py) sobre [`traces/`](./traces/) |
| Armadilha | "Adicionar 'não alucine' ao system prompt" |

Execução:

```powershell
python trace_triage.py
# 01-retrieval-stale.json -> retrieval | chunks defasados
# 02-hallucination.json   -> hallucination
# 03-tool-error-swallowed -> tool_error_handling
# 04-prompt-ignored-rule  -> prompt
# 05-subagent-brief       -> subagent_brief
```

## Caso 6 — Fintech: caching "ativo" com 2% de hit (4.6)

| | |
|---|---|
| Telemetria | `cache_read` ≈ 2%, `cache_creation` alto em toda chamada |
| Causa | System prompt começa com `Hoje é {timestamp}` e nome do cliente → prefixo instável |
| Correção | Estático (tools + política + few-shots) com `cache_control`; dinâmico depois do breakpoint |
| Gate | FCR ≥ baseline − 1 pp; over-refusal ≤ 3%; fatia mínima sem regressão |
| Artefato | [`cache_telemetry.py`](./cache_telemetry.py) |
| Armadilha | Trocar para modelo menor sem eval por fatia |

## Caso 7 — E-commerce: aposentadoria em 5 meses (4.7)

| | |
|---|---|
| Resultado | Acurácia 96,1% (baseline 95,8%) mas `parse_error` 4% (texto antes do JSON) |
| Decisão | **Retune** (instrução de formato + structured output) → revalidar no holdout; **re-baseline** de custo (+18% tokens); **pin** do ID novo |
| Rollout | shadow 7d → canary 10% → 100%; rollback = repin |
| Contingência | Se safety tivesse regredido: **adiar** com pin até 6 semanas antes da retirada |
| Artefato | [`model-migration-plan.yaml`](./model-migration-plan.yaml) |

---

## Mapa rápido caso → objetivo

| Caso | Obj | Sinal-chave |
|------|-----|-------------|
| 1 | 4.1 | Falha em dimensão nunca medida |
| 2 | 4.2 | Outcome → critério; holdout |
| 3 | 4.3 | Judge × humano divergem |
| 4 | 4.4 | Orçamento, trials, A/B |
| 5 | 4.5 | Trace → primeira divergência |
| 6 | 4.6 | Hit rate baixo |
| 7 | 4.7 | Depreciação + regressão |
