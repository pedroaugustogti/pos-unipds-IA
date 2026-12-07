# P3.18 — Tokens, latência e custo (**67%**)

> Skills **4.6 / 2.4** · [`46-custo-latencia.md`](../../04-evaluation-testing-optimization/conteudo/46-custo-latencia.md) · [`24-contexto-tokens.md`](../../02-models-prompting-context/conteudo/24-contexto-tokens.md) · Cache: skill 2.5 (P0.01)

## Cola — alavancas

| Alavanca | Efeito |
|----------|--------|
| Tier menor / roteamento | Custo ↓ latência ↓ (se eval ok) |
| Prompt cache | Input estável barato/rápido |
| Contexto enxuto | Menos tokens; melhor foco |
| Batch / async | Custo ↓ quando SLA permite |
| Thinking budget | Qualidade ↑ custo/latência ↑ |
| Caps de turn/tool | Evita runaway |
| Retrieval top-k | Contexto e latência |

## Ordem típica de otimização

1. Remover contexto inútil / bloat de tools  
2. Cache de prefixo estável  
3. Roteamento de tier  
4. Só então “modelo maior” ou thinking alto  

## Armadilhas

- Cortar retrieval necessário para “salvar tokens” → accuracy cai  
- Otimizar custo violando SLA de latência/accuracy  

## Autoteste

1. Hit rate de cache caiu 40% — primeira checagem?  
2. p95 alto com Sonnet: streaming vs Haiku router vs menos tools?
