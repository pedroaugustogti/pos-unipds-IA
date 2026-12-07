# P2.10 — System prompts, templates, guardrails (**50%**)

> Skill **2.2** · [`22-diagnostico-system-prompt.md`](../../02-models-prompting-context/conteudo/22-diagnostico-system-prompt.md) · Guardrails enforce: [`51-posicionamento-guardrails.md`](../../05-governance-safety-risk/conteudo/51-posicionamento-guardrails.md)

## Cola — diagnosticar system prompt

| Problema | Sintoma | Fix |
|----------|---------|-----|
| Instruções conflitantes | Modelo oscila | Uma hierarquia clara (safety > policy > style) |
| Vago demais | Alucina formato | Schema/exemplos/contratos de saída |
| Overstuffed | Ignora regras do meio | Modularizar; progressive disclosure |
| Safety só no texto | Bypass fácil | Guardrail **fora** do prompt (filtro, tool deny, HITL) |
| Dinâmico no system | Quebra cache / inconsistência | Template estável + variáveis no user |

## Templates

- Blocos versionados: persona · policy · format · tools policy  
- Placeholders só onde muda por tenant/request  
- Eval de regressão quando muda system  

## Armadilhas

- Achar que system prompt = guardrail completo  
- Meter PII/segredo no system  

## Autoteste

1. Onde colocar regra “nunca invente IDs”?  
2. Quando promover regra do prompt para hook/filtro?
