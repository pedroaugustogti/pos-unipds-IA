---
id: ADR-0007
title: Superfície de implantação do assistente de análise de contratos
status: accepted
date: 2026-12-07
deciders: [arquitetura, juridico, plataforma, seguranca, produto]
supersedes: ADR-0004 (rascunho "Anthropic API + Managed Agents")
review_by: 2027-06-07
residual_risk_owner: lead-plataforma
tags: [d1, d6, residencia, superficie, runtime]
---

# ADR-0007 — Superfície de implantação do assistente de contratos

## Contexto

Firma de serviços financeiros constrói assistente Claude para análise de contratos de clientes.

### Restrições (duras)
| # | Restrição | Stakeholder | Fonte |
|---|-----------|-------------|-------|
| R1 | Documentos e **todas as entradas do modelo** permanecem no perímetro do provedor de nuvem da firma | Jurídico | Atestações de residência vigentes + contratos de cliente |
| R2 | Auditoria de acesso e retenção definidas pela firma | Segurança | Política interna SEC-14 |

### Preferências (negociáveis)
| # | Preferência | Stakeholder |
|---|-------------|-------------|
| P1 | Adotar features novas do Claude o mais cedo possível | Produto |
| P2 | Anthropic hospedar e escalar o loop do agente (sem gerir estado de sessão) | Plataforma |

## Drivers de decisão

Residência (eliminatório) > auditoria > custo operacional > velocidade de features.

## Opcoes consideradas

| Opção | R1 Residência | R2 Auditoria | P1 Features | P2 Runtime hospedado | Veredito |
|-------|---------------|--------------|-------------|----------------------|----------|
| A. Marketplace da nuvem da firma + Agent SDK/loop self-hosted | ✔ | ✔ | atraso | ✘ (firma opera) | **Escolhida** |
| B. Anthropic API + Managed Agents | ✘ inputs saem do perímetro | parcial | ✔ | ✔ | Rejeitada: viola R1 |
| C. Anthropic API + espelhar documentos na nuvem | ✘ inputs ainda enviados | parcial | ✔ | ✘ | Rejeitada: espelhar ≠ residência |
| D. Marketplace + runtime hospedado "sem trade-off" | — | — | — | — | Rejeitada: premissa falsa (hospedado não existe em toda superfície) |
| E. Anthropic API + ZDR | ✘ ZDR trata **retenção**, não local de processamento | ✔ | ✔ | ✔ | Rejeitada: não satisfaz R1 |

## Decisão

Implantar via **superfície de marketplace da nuvem da firma**, com **loop do agente self-hosted** (Agent SDK) em conta da firma. Escopo: assistente de contratos (fase 1). Fora de escopo: casos sem dado sujeito a R1.

## Trade-offs aceitos

- **Atraso de features** vs API first-party (betas e novos recursos chegam depois). Produto (P1) aceitou.
- **Ownership do runtime e do estado de sessão** passa à firma (escala, persistência, recuperação, sandbox). Plataforma (P2) aceitou, com alocação de 1,5 FTE.
- **Menos opções de tooling gerenciado** — substituídas por componentes próprios.

## Risco residual

| ID | Risco | Prob. | Impacto | Controle compensatório | Dono | Gatilho de revisão |
|----|-------|-------|---------|------------------------|------|---------------------|
| RR1 | Feature crítica (ex.: nova capacidade de contexto/ferramenta) indisponível por > 90 dias na superfície | Média | Médio | Roadmap trimestral com a nuvem; workaround com Skills/prompt | Produto | Feature em lista de bloqueio > 90 d |
| RR2 | Falha do runtime próprio (estado de sessão perdido) | Média | Alto | Persistência externa + retry com idempotency key + runbook | Plataforma | Incidente Sev2 |
| RR3 | Prompt injection via cláusulas de contrato de terceiros | Média | Alto | Isolamento de privilégio, tools read-only, HITL na ação externa | Segurança | Eval de injeção < 98% bloqueio |
| RR4 | Depreciação de modelo na superfície | Alta | Médio | Pin + re-baseline de evals (D4.7) | Arquitetura | 90 d antes do sunset |

## Consequências

- Positivas: conformidade de residência comprovável; auditoria centralizada.
- Negativas: custo operacional maior; atraso de features; dependência do cronograma da nuvem.
- Operação: on-call da plataforma cobre runtime; runbooks em `runbooks/`.

## Validação

- Teste de egress: nenhum tráfego de input do modelo fora do perímetro (verificado mensalmente).
- Evals: groundedness ≥ 95% no golden set de contratos; eval de injeção.
- Reavaliar em 2027-06-07 ou quando RR1 disparar.

## Referências

Exam Guide v1.1 Amostra 1 (D1) · skill 6.2 · [`adr-template.md`](./adr-template.md)
