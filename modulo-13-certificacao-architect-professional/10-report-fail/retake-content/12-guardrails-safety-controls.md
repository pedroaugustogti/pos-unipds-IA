# P2.12 — Guardrails e controles de safety (**50%**)

> Skill **5.1** · [`51-posicionamento-guardrails.md`](../../05-governance-safety-risk/conteudo/51-posicionamento-guardrails.md) · Injection: [`52-prompt-injection.md`](../../05-governance-safety-risk/conteudo/52-prompt-injection.md) · HITL: [`54-hitl-checkpoints.md`](../../05-governance-safety-risk/conteudo/54-hitl-checkpoints.md)

## Cola — onde colocar o controle

| Camada | Exemplos | Enforceable? |
|--------|----------|:------------:|
| Input filter | PII scrub, jailbreak detect | ✅ |
| Prompt policy | Regras de comportamento | ❌ sozinho |
| Tool/host | Deny list, hooks, sandbox | ✅ |
| Output filter | Toxicity, secrets, schema | ✅ |
| HITL | Aprovação em ação irreversível | ✅ |
| Runtime | Rate limit, budget, kill switch | ✅ |

Regra de ouro: **prompt ≠ controle**. Coloque o guardrail o mais perto possível do **efeito colateral**.

## Armadilhas

- HITL em todo tool call (overkill; prova quer stakes/reversibility)  
- Só system prompt contra injection  
- Filter de output sem least privilege nas tools  

## Autoteste

1. Agente pode `transfer_funds` — onde o gate?  
2. Conteúdo de e-mail untrusted no contexto — qual defesa?
