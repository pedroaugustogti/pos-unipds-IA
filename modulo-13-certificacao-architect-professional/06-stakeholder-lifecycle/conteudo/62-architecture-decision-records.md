# 6.2 — Architecture Decision Records (ADR)

> **CCAR-P · D6 Stakeholders (7%) · Skill 6.2** — *Architecture Decision Records*
> Fonte: Exam Guide v1.1 (7 dez 2026); formato Michael Nygard / MADR; docs Anthropic

## Objetivo

Avaliar um ADR que **falha em tratar uma restrição de stakeholder** e revisá-lo para tornar **trade-offs e risco residual explícitos**. Na prova você recebe um ADR (texto, tabela ou diagrama) e deve apontar o que falta: restrição ignorada, alternativas sem análise, consequências omitidas, dono do risco ausente.

## Conceitos-chave

### Para que serve um ADR

Registro **imutável e datado** de uma decisão arquitetural: contexto → decisão → consequências. Mudança de decisão = **novo ADR** que *supersede* o anterior (não editar histórico). Valor para stakeholders: jurídico, segurança, finanças e operações enxergam *por que* e *o que aceitamos perder*.

### Estrutura mínima defensável

| Seção | Pergunta que responde | Falha comum |
|-------|------------------------|-------------|
| Título + ID + status | Qual decisão? Proposta/aceita/superseded? | Sem status/data |
| Contexto | Quais forças e **restrições** (duras vs preferências) pesam? | Só menciona preferência de produto |
| Stakeholders | Quem exige o quê? (Jurídico, Plataforma, Produto, Segurança) | Um stakeholder dominante |
| Drivers de decisão | Critérios ponderados (residência, custo, latência, ownership) | Critérios implícitos |
| Opções consideradas | ≥ 2–3 alternativas reais, incluindo "não fazer" | Strawman ou opção única |
| Decisão | O que foi escolhido, escopo e condições | Vaga ("usar Claude") |
| **Trade-offs aceitos** | O que perdemos ao escolher? | Ausente ("sem desvantagens") |
| **Risco residual** | O que ainda pode dar errado após os controles? Dono? Gatilho de revisão? | Ausente ou genérico |
| Consequências | Impacto em custo, equipe, operação, compliance | Só benefícios |
| Validação / métricas | Como saberemos que deu certo? | Sem critério |
| Revisão | Quando reavaliar (prazo, evento)? | Nunca |

### Restrição ignorada: como detectar

Cruze cada restrição declarada pelos stakeholders com o ADR:

| Restrição do stakeholder | O ADR deve mostrar |
|--------------------------|--------------------|
| Jurídico: inputs ficam no perímetro da nuvem da firma | Superfície escolhida **satisfaz** residência; ZDR **não** substitui |
| Segurança: sem credencial longa em agente | Modelo de auth, escopo mínimo, rotação |
| Finanças: teto de custo | Estimativa de tokens, cache, tier, budget |
| Operações: on-call sem especialista de IA | Runbook, alertas, ownership |
| Produto: features novas rápido | Trade-off explícito: lag de features aceito pela residência |

Um ADR que decide "Anthropic API + runtime hospedado" ignorando residência atestada é o padrão da Amostra 1 (D1).

### Trade-off vs risco residual

- **Trade-off**: custo **certo** da escolha (ex.: atraso de features na superfície de marketplace; ownership do estado de sessão).
- **Risco residual**: o que **pode** ocorrer mesmo com os controles (ex.: injeção via documento recuperado ainda passa 2% dos casos; migração de modelo pode regredir).
- Cada risco residual precisa de: **probabilidade/impacto**, **controle compensatório**, **dono**, **gatilho** de revisão.

### Escopo de um ADR no ciclo Claude

Boas candidatas a ADR: escolha de superfície (API/Bedrock/Vertex/Foundry); runtime (loop Messages, Agent SDK self-hosted, Managed Agents); padrão (workflow vs agentic); RAG vs busca agentic vs contexto completo; MCP vs API direta; tier de modelo por rota; política de HITL; estratégia de cache; plano de migração de versão; permission modes em CI.

## Armadilhas de prova

| Armadilha | Sinal | Revisão correta |
|-----------|-------|-----------------|
| ADR só lista benefícios | "Vantagens: …" sem "Custos" | Adicionar trade-offs e consequências negativas |
| Alternativas strawman | Opções B/C claramente absurdas | Alternativas viáveis que o stakeholder defenderia |
| Risco residual = "nenhum" | Controle citado como eliminando risco | Residual explícito com dono e gatilho |
| Confundir ADR com design doc | 20 páginas de detalhe | ADR é uma decisão; detalhe vai em design doc |
| Editar ADR antigo | Reescrever histórico | Criar ADR novo que supersede |
| Resolver restrição só com prompt | "Instruímos o modelo a não vazar PII" | Controle arquitetural + residual |
| Ignorar stakeholder de baixo poder | Só produto assinou | Matriz restrição × stakeholder |
| Revisão "melhor" = mais longa | Texto inflado | Priorizar lacuna específica pedida pelo item |

## Exemplo corporativo

**Cenário:** consultoria jurídica da *Contoso Financeira* escolhe superfície para assistente de contratos. O ADR rascunho diz: *"Decisão: Anthropic API com Managed Agents. Motivo: acesso imediato a features e menos operação."* Jurídico exigiu perímetro de nuvem com atestação de residência.

**Falhas:** (1) restrição de residência não aparece; (2) sem alternativa de marketplace; (3) sem trade-offs; (4) sem risco residual; (5) sem dono nem revisão.

**Revisão:** ver [`../exemplos/adr-0007-superficie-assistente-contratos.md`](../exemplos/adr-0007-superficie-assistente-contratos.md) (decisão: marketplace da nuvem da firma; aceita lag de features e ownership do runtime/estado de sessão; residual: lacuna de feature + custo operacional; revisão em 6 meses ou quando a feature X chegar à superfície).

Template reutilizável: [`../exemplos/adr-template.md`](../exemplos/adr-template.md).

## Snippet: front-matter de ADR (gerenciável em CI)

```yaml
---
id: ADR-0007
title: Superficie de implantacao do assistente de contratos
status: accepted            # proposed | accepted | superseded | deprecated
date: 2026-12-07
deciders: [arquitetura, juridico, plataforma, seguranca]
supersedes: null
review_by: 2027-06-07
residual_risk_owner: lead-plataforma
tags: [d1, residencia, superficie]
---
```

Lint simples (falha o PR se faltar trade-off/residual):

```bash
#!/usr/bin/env bash
# adr-lint.sh — roda em CI sobre docs/adr/*.md
set -euo pipefail
for f in docs/adr/*.md; do
  for sec in "## Trade-offs aceitos" "## Risco residual" "## Opcoes consideradas"; do
    grep -q "$sec" "$f" || { echo "FALTA '$sec' em $f"; exit 1; }
  done
done
```

## Checklist

- [ ] Redigir 1 ADR com ≥ 2 alternativas reais, trade-offs e risco residual com dono
- [ ] Cruzar tabela restrição × stakeholder × cobertura no ADR
- [ ] Explicar diferença trade-off vs risco residual em 2 frases
- [ ] Saber quando um ADR é *superseded* em vez de editado
- [ ] Revisar o ADR da Amostra 1 do guia (residência) e apontar 3 lacunas

## Ver também

- [61 SLA inviável](./61-compromissos-inviaveis.md) · [63 Handoff](./63-handoff-operacional.md) · [ESTUDO.md](./ESTUDO.md)
- D1.5 decisões orientadas a valor · D1.6 superfície/runtime · D5.3 ranking de risco
- Guia PT: [Exam Guide v1.1](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
