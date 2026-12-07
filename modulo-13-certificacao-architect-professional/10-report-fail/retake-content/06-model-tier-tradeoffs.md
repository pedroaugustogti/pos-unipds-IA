# P1.06 — Seleção de modelo / trade-offs (**33%**)

> Skill **2.1** · [`21-selecao-tier-modelo.md`](../../02-models-prompting-context/conteudo/21-selecao-tier-modelo.md) · Exemplo: [`caso-02-roteamento-modelos.md`](../../02-models-prompting-context/exemplos/caso-02-roteamento-modelos.md)

## Cola

| Precisa | Tier |
|---------|------|
| Volume alto, classificação, roteamento, latência crítica | **Haiku** |
| Agente/código/RAG “do dia a dia” | **Sonnet** |
| Planejamento difícil, revisão crítica, síntese máxima | **Opus** |

Regra: **menor tier que passa no eval** com margem. Nomes de versão mudam; o eixo é latência × custo × qualidade.

## Padrões

- **Roteamento:** Haiku classifica → Sonnet/Opus  
- **Cascata:** barato primeiro; escala se **validação determinística** falha (não “confiança do modelo”)  
- **Orquestrador forte + workers baratos**

## Armadilhas

- Opus “sempre” para qualidade sem olhar volume/SLA  
- Haiku para multi-hop ambíguo sem eval  
- Escolher por hype de feature, não por restrição do cenário  

## Autoteste

1. p95 apertado + alto volume + classificação → ?  
2. Cascata sobe de tier com base em quê?  
3. Disponibilidade na superfície (Bedrock/Vertex) importa? (sim — ver 1.6)
