# D4 — Evaluation, Testing, and Optimization (17%)

> 7 objetivos · [mapa](../../README.md#mapa-dos-objetivos-blueprint) · Exam Guide v1.1

## O que a prova valida

Lacunas de eval após falha de produção; derivar evals de processos de negócio; LLM-as-judge e bias; design experimental sob orçamento; causa raiz em logs/traces; otimização de custo/latência com piso de qualidade; migração de versão de modelo.

## Trilha

| Obj | Arquivo | One-liner |
|-----|---------|-----------|
| 4.1 | [41-lacunas-avaliacao.md](./41-lacunas-avaliacao.md) | Métrica ausente pré-release (6 dimensões) |
| 4.2 | [42-evals-processos-negocio.md](./42-evals-processos-negocio.md) | Outcome → critério; métodos mistos; tune ≠ test |
| 4.3 | [43-llm-as-judge.md](./43-llm-as-judge.md) | Bias: posição, verbosidade, self-preference, drift |
| 4.4 | [44-design-experimental.md](./44-design-experimental.md) | A/B justo, trials por caso, orçamento |
| 4.5 | [45-causa-raiz-logs.md](./45-causa-raiz-logs.md) | Prompt / retrieval / alucinação / tool / modelo |
| 4.6 | [46-custo-latencia.md](./46-custo-latencia.md) | Telemetria + cache hit rate + piso de qualidade |
| 4.7 | [47-migracao-versao-modelo.md](./47-migracao-versao-modelo.md) | Pin / retune / re-baseline / adiar |

Sequência sugerida: 4.1 → 4.2 → 4.3 → 4.4 (construir o instrumento de medição) → 4.5 → 4.6 → 4.7 (usar o instrumento para operar).

## Mapa mental

```
Falha em produção ──► 4.1 dimensão ausente ──► 4.2 critério derivado do outcome
                                                   │
                         4.3 judge calibrado ◄─────┤
                         4.4 experimento justo ◄───┘
                                  │
        4.5 causa raiz ◄── trace ─┴─► 4.6 custo/latência (piso de qualidade)
                                  └─► 4.7 migração de versão (re-baseline)
```

## Hábitos D4

1. Dimensão **ausente** ≠ mais casos da mesma dimensão.
2. Critério de sucesso vem do **outcome**; restrição dura **não entra em média**.
3. **Tune ≠ test.** Holdout só decide, nunca ajusta.
4. Judge é **instrumento**: calibrar com humanos, ordem balanceada, versão pinada, âncoras anti-drift.
5. A/B justo = mesmo set pareado, uma variável, trials por caso, IC.
6. **Primeiro ponto de divergência** no trace; corrigir a camada certa.
7. Cache hit baixo → **estabilidade do prefixo**, não "mais cache".
8. Toda otimização/migração passa por **gate de qualidade** no harness.
9. Alias móvel = mudança silenciosa; **pin** + re-baseline.

## Exemplos

[`../exemplos/README.md`](../exemplos/README.md): `eval_harness.py`, `judge-rubric.yaml`, `trace_triage.py`, `cache_telemetry.py`, `model-migration-plan.yaml`, `casos-corporativos.md`.

## Checklist

- [ ] Nomear 6 dimensões de métrica (accuracy, groundedness, latency, cost, safety, security)
- [ ] Derivar critério de sucesso a partir de um outcome e separar tune/test
- [ ] Associar 4 bias de judge a testes e mitigações
- [ ] Desenhar A/B com trials por caso e orçamento
- [ ] Isolar causa a partir de um trace fictício
- [ ] Calcular cache hit rate e propor correção sem baixar qualidade
- [ ] Plano de migração com depreciação (pin / retune / re-baseline / adiar)

## Ver também

- [Domínio 4 README](../README.md) · [Domínio 5](../../05-governance-safety-risk/conteudo/ESTUDO.md)
- Guia PT: [../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
