# P1.08 — Riscos, limites e failure modes (**33%**)

> Skill **5.3** · [`53-avaliacao-riscos.md`](../../05-governance-safety-risk/conteudo/53-avaliacao-riscos.md) · Relacionados: 5.1, 5.2, risk-register em `exemplos/`

## Cola — ranquear risco

| Eixo | Pergunta |
|------|----------|
| **Impacto** | Financeiro, safety, legal, reputação? |
| **Probabilidade** | Quão fácil o agente chega nesse estado? |
| **Detectabilidade** | Falha silenciosa vs alarme claro? |
| **Reversibilidade** | Undo fácil ou dano permanente? |

Priorize: **alto impacto + baixa detectabilidade + irreversível**.

## Failure modes típicos (LLM)

| Mode | Mitigação típica |
|------|------------------|
| Alucinação / grounding fraco | Retrieval + citação + eval groundedness |
| Prompt injection | Separar untrusted content; least privilege; allowlist egress |
| Tool misuse / overreach | Remover/restringir tools; HITL |
| Data leakage | Segredo fora do contexto; redaction; DLP |
| Cost/latency runaway | Budgets, caps de turn, cache |
| Supply chain (MCP/plugin) | Allowlist, pin versão, review |
| Overconfidence em SLA | Não prometer 100% accuracy (ver 6.1) |

## Armadilhas

- Tratar “modelo mais forte” como mitigação única de injection  
- Ignorar risco operacional (custo/loop) só focando safety content  

## Autoteste

1. Ordene 3 riscos de um agente de pagamentos.  
2. Qual controle para injection → exfiltração?
