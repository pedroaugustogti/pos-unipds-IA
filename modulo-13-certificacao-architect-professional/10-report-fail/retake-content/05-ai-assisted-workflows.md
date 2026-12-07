# P0.05 — Workflows com tooling AI-assisted (**0%**)

> Skills **7.1 / 7.3** · [`71-packaging-workflows.md`](../../07-developer-productivity-ops/conteudo/71-packaging-workflows.md) · [`73-accountability-codigo-ia.md`](../../07-developer-productivity-ops/conteudo/73-accountability-codigo-ia.md) · Glossário: [`74-glossario-adocao.md`](../../07-developer-productivity-ops/conteudo/74-glossario-adocao.md)

## Por que zerou

Mistura **adoção** (rollout, champions, Skills) com **accountability** (humano dono do merge). Prova pune “outra IA revisa e merge sozinho” e rollout “todo mundo de uma vez sem pacote”.

## Cola de decisão

| Cenário | Melhor movimento |
|---------|------------------|
| 40 times, mesmo checklist de PR | Plugin + command/skill compartilhado |
| Código gerado por IA no main | Review **humano** + CODEOWNERS + branch protection |
| “LLM revisa o PR da LLM” | Apoio ok; **não** substitui ownership |
| Rollout enterprise | Piloto → champions → pacote managed → expansão |
| Stall de adoção (“ninguém usa”) | Champions + Skills com setup + office hours — não só license dump |
| Mudança sensível (auth, billing) | Tier de review mais alto (T2/T3); plan mode antes |

## Accountability checklist

- [ ] Autor humano no PR (mesmo se diff veio da IA)
- [ ] CODEOWNERS em paths críticos
- [ ] CI: testes + secret scan; sem auto-merge cego
- [ ] Hooks/deny para ações perigosas no ambiente do agente
- [ ] Registro de que tooling/versão gerou o patch (quando possível)

## Armadilhas

- Merge automático porque “o agente passou nos testes”
- Rollout all-at-once sem managed settings
- Tratar Skills como substituto de processo de review

## Autoteste

1. O que preserva accountability quando IA escreve 90% do diff?
2. Rollout vs deploy: diferença no glossário D7?
3. Onde plugin ajuda workflow e onde managed settings é obrigatório?

## Ligação

7.2 modes · 6.3 handoff · 5.3 supply-chain risk
