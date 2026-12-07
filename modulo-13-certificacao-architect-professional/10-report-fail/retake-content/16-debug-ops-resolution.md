# P2.16 — Debugging e resolução operacional (**50%**)

> Skill **4.5** · [`45-causa-raiz-logs.md`](../../04-evaluation-testing-optimization/conteudo/45-causa-raiz-logs.md) · Traces exemplo: [`../../04-evaluation-testing-optimization/exemplos/traces/`](../../04-evaluation-testing-optimization/exemplos/traces/)

## Cola — isolar causa

| Sintoma | Hipóteses | Onde olhar |
|---------|-----------|------------|
| Resposta ignora regra | Prompt conflict / cache stale / modelo | Diff system; versão; stop_reason |
| Alucinação de fato | Retrieval stale / grounding | Trace de retrieval; docs ids |
| Tool “não usada” | Bloat / descrição ruim / deny | Lista tools; logs de seleção |
| Erro engolido | Agente continua após `is_error` | Spans tool_result |
| Só um tenant ruim | Config/tenant prompt / dados | Segmentar métricas |
| Regressão pós-deploy | Modelo/prompt/index | Canary + eval diff |

## Regra de prova

Corrija a **causa** (wrapper, retrieval, tool, modelo) — não só “melhorar o log” ou “pedir no prompt para tentar de novo”.

## Armadilhas

- Restart do pod como fix de alucinação  
- Aumentar temperatura “para variar” em bug de grounding  

## Autoteste

1. Trace mostra tool error + resposta final confiante → causa?  
2. Ordem de triage: métrica → trace → prompt version → eval
