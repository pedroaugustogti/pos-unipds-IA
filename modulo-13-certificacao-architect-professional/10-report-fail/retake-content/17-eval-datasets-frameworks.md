# P3.17 — Datasets e frameworks de avaliação (**67%**)

> Skills **4.1 / 4.2** · [`41-lacunas-avaliacao.md`](../../04-evaluation-testing-optimization/conteudo/41-lacunas-avaliacao.md) · [`42-evals-processos-negocio.md`](../../04-evaluation-testing-optimization/conteudo/42-evals-processos-negocio.md) · Judge: [`43-llm-as-judge.md`](../../04-evaluation-testing-optimization/conteudo/43-llm-as-judge.md)

## Cola

| Tipo de teste | Quando |
|---------------|--------|
| Golden / offline | Regressão de prompt/modelo |
| Unit de tool | Contrato de tool isolado |
| Trajectory / multi-turn | Agentes com estado |
| Online / amostragem | Drift em produção |
| LLM-as-judge | Rubricas subjetivas (com calibração) |
| Determinístico | Schema, regex, policy hard |

## Dataset bom

- Casos do **processo de negócio** (não só happy path)  
- Edge + adversarial (injection, vazio, idioma)  
- Labels revisados; versionados com o sistema  
- Métricas alinhadas a SLA (accuracy, latency, cost, safety)

## Armadilhas

- Só “BLEU/ROUGE” genérico sem outcome  
- Judge sem rubrica / sem consenso humano  
- Cobrir só o demo path  

## Autoteste

1. De onde derivar casos se o processo é “reembolso”?  
2. Lacuna típica quando só há eval offline?
