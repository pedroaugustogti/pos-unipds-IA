# D5 — Governance, Safety, and Risk Management (16%)

> 6 objetivos · [mapa](../../README.md#mapa-dos-objetivos-blueprint)

## O que a prova valida

Guardrails; prompt injection; ranking de riscos; HITL por reversibilidade; controles de conformidade; bias.

## Trilha

| Obj | Arquivo | One-liner |
|-----|---------|-----------|
| 5.1 | [51-posicionamento-guardrails.md](./51-posicionamento-guardrails.md) | Fechar misuse path |
| 5.2 | [52-prompt-injection.md](./52-prompt-injection.md) | Conteúdo não-confiável ≠ instrução |
| 5.3 | [53-avaliacao-riscos.md](./53-avaliacao-riscos.md) | Ranking por exposição |
| 5.4 | [54-hitl-checkpoints.md](./54-hitl-checkpoints.md) | Gate só no irreversível |
| 5.5 | [55-controles-conformidade.md](./55-controles-conformidade.md) | Residência, ZDR, PII, audit |
| 5.6 | [56-bias-mitigacao.md](./56-bias-mitigacao.md) | Fonte → mitigação |

## Hábitos D5

- Amostra 3 = B: gate só no billing change irreversível
- Confidence threshold ≠ controle determinístico
- Review pós-execução não impede cobrança

## Checklist

- [ ] Mapear 6 passos → onde precisa HITL
- [ ] Controles contra injection via retrieval/MCP/Skills
- [ ] Amostra 3 do guia

## Prova

[`../prova/PROVA.md`](../prova/PROVA.md)
