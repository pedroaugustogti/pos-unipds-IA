# D1 — Solution Design and Architecture (18%)

> 6 objetivos · [mapa blueprint](../../README.md#mapa-dos-objetivos-blueprint) · Guia PT Seção 5 · Fonte: Exam Guide v1.1

## O que a prova valida

Delegação Claude/sistema/humano; arquitetura ponta a ponta; padrões (workflow / agentic / augmented LLM / Skills); orquestrador/subagente; decisões por valor de negócio; superfície de implantação + runtime sob compliance.

## Trilha

| Obj | Arquivo | One-liner | Pergunta que a prova faz |
|-----|---------|-----------|--------------------------|
| 1.1 | [11-delegacao-claude-humanos.md](./11-delegacao-claude-humanos.md) | Claude vs sistema vs humano | Quem faz cada etapa e por quê (reversibilidade, stakes, accountability)? |
| 1.2 | [12-avaliacao-arquitetura-e2e.md](./12-avaliacao-arquitetura-e2e.md) | Onde a arquitetura quebra primeiro | Qual componente falha sob carga ou desconfiança? |
| 1.3 | [13-selecao-padrao-arquitetural.md](./13-selecao-padrao-arquitetural.md) | Workflow / agentic / augmented / Skills | Qual o padrão mais simples que atende? |
| 1.4 | [14-orquestrador-subagente.md](./14-orquestrador-subagente.md) | Decomposição e error recovery | Onde falham limites, controle, síntese? |
| 1.5 | [15-decisoes-orientadas-valor.md](./15-decisoes-orientadas-valor.md) | Outcome sob custo/SLA | Qual opção maximiza valor mensurável no teto? |
| 1.6 | [16-superficie-runtime.md](./16-superficie-runtime.md) | API / Bedrock / Vertex / Foundry + runtime | Qual restrição dura decide e qual trade-off aceitar? |

**Exemplos:** [`../exemplos/`](../exemplos/)

## Mapa mental

```text
Processo de negócio
  └─ 1.1 quem faz cada etapa? (código | Claude | colaborativo | humano)
       └─ 1.3 qual padrão? (augmented → workflow → agentic; Skill p/ reuso)
            └─ 1.4 se multi-agente: limites, controle, síntese, erros
                 └─ 1.2 revisar e2e: o que quebra primeiro?
                      └─ 1.5 vale o custo? (pilares de valor sob teto)
                           └─ 1.6 onde roda? (superfície + runtime; hard constraint)
```

## Hábitos D1

- Residência atestada = restrição dura (ZDR não resolve; "espelhar dados" não resolve)
- Preferência de feature/hosting **não** anula compliance
- "Sem trade-off" quase sempre errado
- Números de negócio em código; confiança do modelo não é gate
- Gate humano por **reversibilidade + stakes**, não em tudo
- Padrão mais simples que atende; autonomia exige controles compensatórios
- Falha de síntese/limite de tarefa → contrato e escopo, não "modelo maior"

## Checklist

- [ ] Matriz Claude / sistema / humano / colaborativo (1.1)
- [ ] Apontar o componente que quebra primeiro e a mudança mínima (1.2)
- [ ] Escolher e justificar workflow vs agentic vs Skill (1.3)
- [ ] Brief + contrato de resultado + recuperação de erro de subagente (1.4)
- [ ] Opção vencedora com custo/SLA/qualidade explícitos (1.5)
- [ ] Trade-offs de cada superfície e runtime (1.6)
- [ ] Amostra 1 do guia (gabarito A) explicada alternativa por alternativa

## Exemplos práticos

| Caso | Foco |
|------|------|
| [caso-01-delegacao-garantia.md](../exemplos/caso-01-delegacao-garantia.md) | Matriz de delegação (1.1) |
| [caso-02-contract-assistant-residencia.md](../exemplos/caso-02-contract-assistant-residencia.md) | Superfície + runtime (1.6) |
| [caso-03-orquestrador-due-diligence.md](../exemplos/caso-03-orquestrador-due-diligence.md) | Orquestrador/subagente (1.4) |
