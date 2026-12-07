# D2 — Claude Models, Prompting, and Context Engineering (13%)

> 6 objetivos · [mapa](../../README.md#mapa-dos-objetivos-blueprint) · Fonte: Exam Guide v1.1

## O que a prova valida

Tier de modelo; diagnóstico de system prompt; técnicas de prompting; economia de tokens/caching; breakpoints e packaging; reasoning effort e lifecycle (editing / memory / compaction).

## Trilha

| Obj | Arquivo | One-liner | Pergunta que a prova faz |
|-----|---------|-----------|--------------------------|
| 2.1 | [21-selecao-tier-modelo.md](./21-selecao-tier-modelo.md) | Latency × cost × quality | Qual tier atende e por que os outros falham? |
| 2.2 | [22-diagnostico-system-prompt.md](./22-diagnostico-system-prompt.md) | Underspecification sem over-constrain | Qual revisão restringe escopo/formato/comportamento? |
| 2.3 | [23-tecnicas-prompting.md](./23-tecnicas-prompting.md) | Zero/few-shot, thinking, structured | Qual técnica para este padrão de falha, sem custo extra? |
| 2.4 | [24-contexto-tokens.md](./24-contexto-tokens.md) | Orçamento e caching | Onde está o consumo e como reduzir sem perder info? |
| 2.5 | [25-cache-breakpoints.md](./25-cache-breakpoints.md) | Estável antes do dinâmico | Onde pôr breakpoints e o que quebra o cache? |
| 2.6 | [26-reasoning-lifecycle.md](./26-reasoning-lifecycle.md) | Agentes long-running | Effort + editing vs memory vs compaction? |

**Exemplos:** [`../exemplos/`](../exemplos/)

## Mapa mental

```text
Caso de uso
  └─ 2.1 tier: menor que passa no eval (SLA + custo + qualidade)
       └─ 2.2 system prompt: escopo + formato + incerteza (sem excesso)
            └─ 2.3 técnica: zero → few-shot → reasoning → structured (por padrão de falha)
                 └─ 2.4 contexto: o que entra, quanto custa, o que cachear
                      └─ 2.5 layout: tools → system → docs → histórico → turno atual
                           └─ 2.6 longo prazo: effort por etapa + editing/memory/compaction
```

## Hábitos D2

- Menor tier que passa no eval; rejeitar alternativas com motivo
- Melhor prompt/contexto **antes** de tier maior
- Cada técnica responde a um **padrão de falha** (não aplicar por moda)
- Thinking só em tarefa difícil; `max_tokens` > `budget_tokens`
- Cache = prefixo; dinâmico depois do breakpoint; ≤ 4 breakpoints
- Fatos críticos fora de resumos (memória/estado externo)
- Aritmética, permissões e fatos → código/retrieval, não prompt

## Tabela rápida: problema → solução

| Sintoma | Primeiro passo |
|---------|----------------|
| Custo alto, prefixo repetido | Cache (2.4/2.5) |
| Formato inconsistente | Especificar formato + few-shot / structured (2.2/2.3) |
| Alucinação | Política de incerteza + retrieval (2.2/2.4) |
| Erro em raciocínio multi-passo | Thinking/CoT (2.3/2.6) |
| Latência alta em tarefa simples | Tier menor / menos thinking (2.1/2.6) |
| Agente esquece após horas | Memory + compaction (2.6) |
| Resultados de tool inflam histórico | Context editing (2.6) |

## Checklist

- [ ] Justificar rejeição de cada tier alternativo (2.1)
- [ ] Diagnosticar under vs over-specification e propor revisão (2.2)
- [ ] Escolher técnica pelo padrão de falha (2.3)
- [ ] Calcular onde o orçamento de tokens vai (2.4)
- [ ] Desenhar prompt com cache breakpoints corretos (2.5)
- [ ] Escolher editing vs memory vs compaction e alocar effort (2.6)

## Exemplos práticos

| Caso | Foco |
|------|------|
| [caso-01-cache-layout.md](../exemplos/caso-01-cache-layout.md) | Layout de cache e economia (2.4/2.5) |
| [caso-02-roteamento-modelos.md](../exemplos/caso-02-roteamento-modelos.md) | Roteamento de tier (2.1) |
| [caso-03-contexto-agente-longo.md](../exemplos/caso-03-contexto-agente-longo.md) | Lifecycle de contexto (2.6) |
