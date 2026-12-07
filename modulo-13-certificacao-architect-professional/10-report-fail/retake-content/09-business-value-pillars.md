# P2.09 — Business value pillars (**50%**)

> Skill **1.5** · [`15-decisoes-orientadas-valor.md`](../../01-solution-design-architecture/conteudo/15-decisoes-orientadas-valor.md)

## Pilares (alinhar arquitetura ao valor)

| Pilar | Pergunta de design |
|-------|-------------------|
| **Efficiency** | Menos tempo/custo por unidade de trabalho? |
| **Transformation** | Novo produto/capacidade que não existia? |
| **Productivity** | Throughput humano (dev, suporte, vendas)? |
| **Cost** | $/tarefa, $/ticket, TCO (modelo + infra + ops)? |
| **SLAs** | Latência, disponibilidade, accuracy mínima, compliance? |

## Cola

- Cenário com SLA duro → restrição **vence** preferência de modelo/feature  
- “Economizar tokens” sem métrica de negócio → fraco; amarre a cost pillar  
- Transformação ≠ só chatbot cosmético; precisa outcome mensurável  

## Armadilhas

- Otimizar só latency quando o valor declarado é accuracy regulatória  
- Ignorar SLA já contratado no discovery  

## Autoteste

1. Mapear 1 decisão de arquitetura a cada pilar.  
2. Quando cost pillar conflita com SLA — quem ganha?
