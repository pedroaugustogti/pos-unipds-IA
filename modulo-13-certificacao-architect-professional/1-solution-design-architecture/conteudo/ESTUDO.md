# D1 — Solution Design and Architecture (18%)

> 6 objetivos · [mapa blueprint](../../README.md#mapa-dos-objetivos-blueprint) · Guia PT Seção 5

## O que a prova valida

Delegação Claude/humano; arquitetura e2e; padrões (workflow/agentic/Skills); orquestrador/subagente; decisões por valor de negócio; superfície de implantação + runtime sob compliance.

## Trilha

| Obj | Arquivo | One-liner |
|-----|---------|-----------|
| 1.1 | [11-delegacao-claude-humanos.md](./11-delegacao-claude-humanos.md) | Claude vs humano vs colaborativo |
| 1.2 | [12-avaliacao-arquitetura-e2e.md](./12-avaliacao-arquitetura-e2e.md) | Onde a arquitetura quebra primeiro |
| 1.3 | [13-selecao-padrao-arquitetural.md](./13-selecao-padrao-arquitetural.md) | Workflow / agentic / Skills |
| 1.4 | [14-orquestrador-subagente.md](./14-orquestrador-subagente.md) | Decomposição e error recovery |
| 1.5 | [15-decisoes-orientadas-valor.md](./15-decisoes-orientadas-valor.md) | Outcome sob custo/SLA |
| 1.6 | [16-superficie-runtime.md](./16-superficie-runtime.md) | API / Bedrock / Vertex / Foundry + runtime |

**Exemplos:** [`../exemplos/`](../exemplos/)

## Hábitos D1

- Residência atestada = restrição dura (ZDR não resolve)
- Preferência de feature/hosting não anula compliance
- “Sem trade-off” quase sempre errado

## Checklist

- [ ] Matriz Claude / humano / colaborativo
- [ ] Trade-offs de cada superfície de implantação
- [ ] Amostra 1 do guia (gabarito A)

## Prova

[`../prova/PROVA.md`](../prova/PROVA.md)
