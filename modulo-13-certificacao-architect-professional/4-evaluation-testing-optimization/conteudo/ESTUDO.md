# D4 — Evaluation, Testing, and Optimization (17%)

> 7 objetivos · [mapa](../../README.md#mapa-dos-objetivos-blueprint)

## O que a prova valida

Lacunas de eval; derivar evals de processos de negócio; LLM-as-judge/bias; design experimental; causa raiz em logs; custo/latência; migração de versão.

## Trilha

| Obj | Arquivo | One-liner |
|-----|---------|-----------|
| 4.1 | [41-lacunas-avaliacao.md](./41-lacunas-avaliacao.md) | Métrica ausente pré-release |
| 4.2 | [42-evals-processos-negocio.md](./42-evals-processos-negocio.md) | Outcome → critério de sucesso |
| 4.3 | [43-llm-as-judge.md](./43-llm-as-judge.md) | Bias do judge |
| 4.4 | [44-design-experimental.md](./44-design-experimental.md) | Comparar configs sob orçamento |
| 4.5 | [45-causa-raiz-logs.md](./45-causa-raiz-logs.md) | Prompt/retrieval/tool/model |
| 4.6 | [46-custo-latencia.md](./46-custo-latencia.md) | Telemetria + cache hits |
| 4.7 | [47-migracao-versao-modelo.md](./47-migracao-versao-modelo.md) | Pin / retune / re-baseline / defer |

## Checklist

- [ ] Nomear 6 dimensões de métrica (accuracy, groundedness, latency, cost, safety, security)
- [ ] Isolar causa a partir de um trace fictício
- [ ] Plano de migração com depreciação

## Prova

[`../prova/PROVA.md`](../prova/PROVA.md)
