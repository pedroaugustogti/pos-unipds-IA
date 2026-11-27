# Checklist — Review de código gerado/assistido por IA

PR: ______  Autor humano responsável: ______  Revisor(es): ______  Tier: ☐T0 ☐T1 ☐T2 ☐T3

## A. Autor (atestação — antes de pedir review)
- [ ] Li e **entendo** cada mudança; consigo explicá-las sem o agente
- [ ] Partes geradas por IA identificadas (label `ai-assisted`, trailer `AI-Assisted:`)
- [ ] Testes executados e verdes; **testes novos revisados por mim** (não só gerados)
- [ ] Sem segredos/PII; dependências novas justificadas (licença, manutenção, SCA)
- [ ] Descrevi risco, impacto e **rollback**
- [ ] PR pequeno o bastante para revisão real (≤ ~400 linhas ou justificado)

## B. Revisor humano
- [ ] Verifiquei a **intenção** (resolve o requisito certo?) além da sintaxe
- [ ] Revisei caminhos de erro, authz, limites, concorrência, idempotência
- [ ] Testes cobrem comportamento relevante, não são tautológicos (mutação/propriedade se T2)
- [ ] Nenhuma alteração em guardrails (`.claude/`, hooks, permissões) sem Segurança
- [ ] Não aprovei apenas porque "a IA revisou"/"CI verde"

## C. Controles automáticos (devem estar **obrigatórios**)
- [ ] CI: build, testes, lint
- [ ] SAST + SCA + secret scan + licença
- [ ] CODEOWNERS aplicado (T2/T3: ≥ 2 aprovações, incluindo Segurança/Plataforma)
- [ ] Branch protection: sem push direto, sem force-push, sem bypass por bot
- [ ] Agente **não** tem permissão de merge/push na branch protegida

## D. Pós-merge
- [ ] Deploy gradual (canary/feature flag) para T2/T3
- [ ] Monitoração e alerta do componente alterado
- [ ] Log da sessão/trace arquivado (retenção conforme política)

## Decisão
☐ Aprovado por ______ (humano nomeado) · ☐ Mudanças solicitadas · ☐ Escalar para Segurança

> Regra: **a IA acelera; a pessoa responde.** Sem humano nomeado e gate pré-merge, não há accountability.
