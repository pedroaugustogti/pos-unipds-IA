# 7.3 — Accountability por código gerado por IA

> **CCAR-P · D7 Dev Productivity (8%) · Skill 7.3** — *Accountability for AI-Generated Code*
> Fonte: Exam Guide v1.1 (7 dez 2026); práticas de code review / supply chain; docs Claude Code (GitHub Actions, hooks)

## Objetivo

Analisar um **processo de review** e identificar o **controle que preserva o ownership humano** do código gerado por IA. A pergunta de fundo: *quando o agente escreveu, quem responde por isso?* Resposta: **sempre uma pessoa nomeada** — IA acelera, não assume responsabilidade.

## Conceitos-chave

### Princípios

1. **Humano nomeado é o autor responsável** do PR (o commit pode ter co-autoria da IA, mas o *owner* é humano).
2. **Revisor ≠ autor** quando possível; aprovação obrigatória por quem **entende** a mudança, não "clicar approve".
3. **Review proporcional ao risco**: caminhos críticos (auth, pagamentos, infra, migrações, segurança) exigem mais.
4. **Verificação determinística antes de humana**: CI, testes, lint, SAST, SCA, secret scan — IA não pode "aprovar a si mesma".
5. **Rastreabilidade**: saber o que foi gerado por IA, por qual modelo/versão, com qual prompt/sessão.
6. **Segregação**: agente que escreveu **não** é o único gate que aprova; revisão por IA é **apoio**, não substituto.

### O que quebra o ownership (anti-padrões)

| Anti-padrão | Por que quebra | Controle correto |
|-------------|----------------|-------------------|
| Auto-merge de PR do agente sem humano | Ninguém respondeu pela mudança | Branch protection + **aprovação humana obrigatória** |
| "IA revisou, está ok" como único review | Mesmo viés/falha correlacionada | Review humano; IA como triagem adicional |
| Aprovar diffs gigantes sem entender | Rubber-stamping | Limitar tamanho; PRs pequenos; autor explica |
| Agente com permissão de push na main | Pula gate | Agente abre PR; push direto negado (permissões + branch rules) |
| Sem rastreio de origem | Auditoria impossível | Trailer `Co-authored-by`/`AI-Assisted`, label no PR, log da sessão |
| Autor desconhece o que submeteu | Responsabilidade difusa | **Autor deve conseguir explicar** cada mudança; checklist de atestação |
| Cobertura de teste gerada pela mesma IA que gerou o código | Testes tautológicos | Revisão humana dos testes; testes de propriedade; mutação |
| Review igual para tudo | Esforço mal alocado | Risk-tiering com CODEOWNERS |

### Camadas de controle (defesa em profundidade)

| Camada | Controle | Determinístico? |
|--------|----------|-----------------|
| Geração | `CLAUDE.md`, convenções, plan mode | Não (guidance) |
| Pré-commit/hook | Secret scan, lint, formatação (`PostToolUse`, pre-commit) | **Sim** |
| CI | Testes, SAST/SCA, licença, SBOM | **Sim** |
| Review | **CODEOWNERS** + aprovação humana mínima | Processo |
| Merge | Branch protection (reviews obrigatórios, checks obrigatórios, sem force-push) | **Sim** |
| Pós-merge | Canary, feature flag, monitoração, rollback | **Sim** |
| Auditoria | Metadados de IA no PR, retenção de transcript | **Sim** |

### Risk-tiering de review

| Tier | Exemplos de path | Exigência |
|------|-------------------|-----------|
| T0 | Docs, testes isolados | 1 aprovação; CI verde |
| T1 | Lógica de negócio comum | 1 aprovação do owner do módulo |
| T2 | Auth, pagamentos, dados pessoais, infra/IaC, migrações | **2 aprovações** (inclui owner de segurança/plataforma); testes adicionais; checklist de atestação |
| T3 | Mudança em guardrails/permissões/hook/managed settings | Aprovação de Segurança; **nunca** auto-merge |

### Atestação do autor (exemplo)

O autor humano declara no PR: (a) li e entendo cada linha; (b) rodei testes localmente/CI; (c) verifiquei dependências novas; (d) sem segredos; (e) partes geradas por IA estão marcadas; (f) risco e rollback descritos.

### Métricas de saúde (sem virar vigilância)

Tempo de review, taxa de rejeição de PRs assistidos por IA, incidentes originados em código assistido, cobertura de testes revisados por humano, % de PRs T2 com 2 aprovações.

## Armadilhas de prova

| Armadilha | Resposta correta |
|-----------|------------------|
| "Usar outro modelo para revisar e dispensar humano" | IA revisora ajuda; **ownership e aprovação são humanos** |
| "Aumentar a cobertura de testes gerados" | Não resolve ownership; testes também precisam de revisão humana |
| "Proibir uso de IA" | Excessivo; controle é processo (aprovação, rastreio, risk-tiering) |
| "Confiar no `CLAUDE.md` para exigir revisão" | Guidance; usar **branch protection/CODEOWNERS** |
| "Dar permissão de merge ao agente se testes passarem" | Testes são necessários, **não suficientes** |
| "Review pós-merge" para T2 | Reversibilidade/stakes pedem gate **pré-merge** |
| "Co-author da IA basta" | Precisa de **humano responsável** nomeado |
| "Mais revisores = mais accountability" | Difunde responsabilidade; melhor: owner claro + tiering |

## Exemplo corporativo

*Fintech Zafir* adotou Claude Code; auditoria achou 12 PRs em `payments/` mesclados por bot após CI verde, sem humano.

Correção (controle que **preserva ownership**):
- Branch protection na `main`: ≥ 1 aprovação humana; para `payments/**` e `infra/**`, **2** incluindo `@zafir/security`; CODEOWNERS.
- Agente restrito a **abrir PR** (sem permissão de push/merge; deny de `git push` na main via hook/permissões).
- Template de PR com **atestação do autor** + campo "partes geradas por IA".
- CI obrigatório: testes, SAST, secret scan; testes gerados passam por revisão humana.
- Trailer `AI-Assisted: claude-code <modelo>` + log da sessão arquivado.

Artefatos: [`../exemplos/accountability-review-checklist.md`](../exemplos/accountability-review-checklist.md), [`../exemplos/CODEOWNERS`](../exemplos/CODEOWNERS), [`../exemplos/pull_request_template.md`](../exemplos/pull_request_template.md), [`../exemplos/branch-protection.json`](../exemplos/branch-protection.json).

## Snippet: CODEOWNERS por risco

```text
# T2/T3: exigem owner de segurança/plataforma
/payments/**           @zafir/payments @zafir/security
/auth/**               @zafir/security
/infra/**              @zafir/platform @zafir/security
/.claude/**            @zafir/security
/managed-settings/**   @zafir/security
*                      @zafir/engineering
```

## Checklist

- [ ] Explicar por que "IA revisou" não substitui humano
- [ ] Montar controles: branch protection + CODEOWNERS + atestação + rastreio
- [ ] Desenhar risk-tiering T0–T3
- [ ] Impedir o agente de mergear/pushar na main (permissão + hook + branch rule)
- [ ] Citar 3 anti-padrões de ownership e correção de cada
- [ ] Resolver 1 cenário no estilo amostra do guia

## Ver também

- [71 Packaging](./71-packaging-workflows.md) · [72 SDK config](./72-agent-sdk-config.md) · [ESTUDO.md](./ESTUDO.md)
- D1.1 delegação Claude × humano · D5.4 HITL · D5.3 supply-chain
- Guia PT: [Exam Guide v1.1](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
