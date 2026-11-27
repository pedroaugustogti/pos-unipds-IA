# D6 — Stakeholder Communication and Lifecycle Management (7%)

> 3 skills · [mapa](../../README.md#mapa-dos-objetivos-blueprint) · **v1.1 (7 dez 2026): peso caiu de 14% → 7%** (≈ 4 itens de 60 pontuados)

## Objetivo

Comunicar decisões a stakeholders sem prometer o que a arquitetura não entrega, registrar decisões com trade-offs e risco residual, e entregar o sistema à operação sem lacunas bloqueantes.

## Peso e estratégia

| Item | Valor |
|------|-------|
| Peso v1.1 | **7%** (era 14% na v1.0) → ~4 de 60 itens pontuados |
| Esforço de estudo | 1 dia (Dia 18) — alto retorno por item: o raciocínio é transferível a D1/D5 |
| Natureza | Itens de **julgamento**: achar o que está errado/ausente em um artefato e propor a correção específica |
| Nota | A v1.1 não nomeia mais GDPR/HIPAA/FedRAMP no texto do guia; compliance é cobrado como **controle arquitetural** (D5.5) |

## Trilha

| Skill | Arquivo | One-liner | O que identificar | O que especificar |
|-------|---------|-----------|-------------------|-------------------|
| 6.1 | [61-compromissos-inviaveis.md](./61-compromissos-inviaveis.md) | SLA que Claude não cumpre | Garantia determinística, disponibilidade > cadeia, métrica indefinida | Esclarecimento/mudança: SLO estatístico, escopo, remédio |
| 6.2 | [62-architecture-decision-records.md](./62-architecture-decision-records.md) | ADR + trade-off + residual | Restrição ignorada, alternativas fracas, residual ausente | ADR revisado |
| 6.3 | [63-handoff-operacional.md](./63-handoff-operacional.md) | Runbook/dependências | Premissa/dependência/runbook ausente que bloqueia operação | Documentação específica |

## Cola rápida

| Se o item diz… | Pense… |
|----------------|--------|
| "100% / sempre / nunca" sobre saída do modelo | Compromisso inviável → métrica estatística + gate |
| "99,99% ponta a ponta" | Disponibilidade composta; fallback; modo degradado |
| ADR só com vantagens | Falta trade-off, alternativas reais, residual com dono |
| Restrição de stakeholder sumiu do ADR | Cruzar restrição × decisão; restrição dura vence preferência |
| Handoff com diagrama + README | Falta runbook por alerta, dono de dependência, premissas com sinal |
| "Operação depende do autor" | Handoff incompleto |
| ZDR resolvendo residência | Errado — retenção ≠ local de processamento |

## Exemplos / artefatos corporativos

Em [`../exemplos/`](../exemplos/):

| Artefato | Uso |
|----------|-----|
| `adr-template.md` | Template ADR com trade-offs e residual |
| `adr-0007-superficie-assistente-contratos.md` | ADR revisado (Amostra 1/D1) |
| `sla-negociacao-memo.md` | Memo de renegociação de SLA |
| `sla_composta.py` | Calcula disponibilidade composta |
| `handoff-checklist.md` | Checklist de handoff para operações |
| `runbook-429-rate-limit.md` | Runbook exemplo |
| `handoff_lint.py` + `handoff.example.yaml` | Valida manifesto de handoff |

## Checklist final do domínio

- [ ] Redigir 1 ADR com trade-off e residual risk (com dono e gatilho de revisão)
- [ ] Reescrever 3 cláusulas de SLA inviáveis como SLOs defensáveis
- [ ] Calcular disponibilidade composta e justificar fallback
- [ ] Checklist de handoff (assumptions, deps, runbooks, kill switch, ciclo de vida do modelo)
- [ ] Resolver 3 cenários próprios no formato "identificar + especificar"

## Fontes

Exam Guide v1.1 · szymonpaluch (CCAR-P, pesos antes/depois) · DEV.to "Dec 7 changes" · certprep/velza/certdrill (comparativos v1.0 × v1.1) · docs Anthropic (rate limits, modelos/depreciação)
