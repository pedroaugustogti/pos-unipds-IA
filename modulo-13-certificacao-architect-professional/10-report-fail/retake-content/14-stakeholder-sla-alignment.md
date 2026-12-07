# P2.14 — Stakeholders, feedback e SLAs (**50%**)

> Skill **6.1** · [`61-compromissos-inviaveis.md`](../../06-stakeholder-lifecycle/conteudo/61-compromissos-inviaveis.md)

## Cola — compromissos inviáveis

| Pedido típico | Por que inviável | Como realinhar |
|---------------|------------------|----------------|
| “100% accuracy” | LLM probabilístico | Accuracy alvo + HITL + fallback |
| “Zero latência + Opus + contexto enorme” | Trade-off físico | Tier/cache/async |
| “Sem logs por privacy, mas auditar tudo” | Conflito | Redaction + campos mínimos |
| “Mesmo SLA de sistema determinístico” | Variância | SLO com percentis + error budget |
| Feature banida por residência | Compliance | Superfície/região correta |

## Feedback loops

- Expectativa ≠ demo cherry-picked  
- Medir outcome de negócio, não só “usuário gostou do chat”  
- Mudança de SLA → reabrir ADR e eval gates  

## Armadilhas

- Aceitar SLA de 99.99% accuracy em geração livre  
- Prometer data residency sem escolher superfície  

## Autoteste

1. Reformule “nunca erra” em compromisso suportável.  
2. Quem precisa assinar mudança de SLA?
