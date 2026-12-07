# P2.13 — Comunicar decisões e trade-offs (**50%**)

> Skill **6.2** · [`62-architecture-decision-records.md`](../../06-stakeholder-lifecycle/conteudo/62-architecture-decision-records.md)

## Cola — ADR enxuto

| Campo | Conteúdo |
|-------|----------|
| **Context** | Força / restrição (SLA, compliance, volume) |
| **Decision** | O que foi escolhido |
| **Alternatives** | 1–2 rejeitadas com porquê |
| **Consequences** | Custo, lock-in, ops, riscos |
| **Status** | Proposed / Accepted / Superseded |

## Na prova

- Stakeholder pede “por que não X?” → trade-off explícito (latência vs accuracy, self-host vs managed)  
- Decisão sem alternativas consideradas → fraca  
- Preferência de vendor sem restrição dura → perde para compliance/residência  

## Armadilhas

- ADR virar novela; falta decisão  
- Esconder trade-off negativo  

## Autoteste

1. Escreva ADR de 5 linhas: Messages API loop vs Managed Agents.  
2. Qual campo evita “decisão sem contexto”?
