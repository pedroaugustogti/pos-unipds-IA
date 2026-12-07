# 6.3 — Completude do handoff operacional

> **CCAR-P · D6 Stakeholders (7%) · Skill 6.3** — *Operational Handoff Completeness*
> Fonte: Exam Guide v1.1 (7 dez 2026); práticas SRE/ITIL; docs Anthropic (observabilidade, rate limits, depreciação de modelos)

## Objetivo

Dado um pacote de handoff (doc, runbook, diagrama), **identificar a premissa, dependência ou runbook ausente que bloquearia a operação** e **especificar a documentação necessária**. O time de operações recebe o sistema e precisa operar às 3 da manhã sem o autor.

## Conceitos-chave

### O que "completo" significa

Handoff é completo quando um operador que **não construiu** o sistema consegue: (1) entender o que ele faz; (2) detectar degradação; (3) agir em incidentes comuns; (4) mudar configuração com segurança; (5) escalar corretamente; (6) migrar/depreciar sem surpresa.

### Matriz de completude (específica para sistemas Claude)

| Área | Itens obrigatórios | Lacuna típica que bloqueia |
|------|--------------------|-----------------------------|
| **Visão e escopo** | Objetivo, o que o agente **não** faz, fronteira humano × Claude | Operador não sabe o que escalar |
| **Premissas** | Volume esperado, idioma, tamanho de contexto, modelo/snapshot pinado, região, SLO | Premissa de volume não escrita → rate limit em produção |
| **Dependências** | API/superfície, MCP servers, tools, retrieval/índice, KMS/segredos, filas, IdP | Dependência crítica sem dono/contato/SLA |
| **Segredos e acesso** | Onde ficam chaves, rotação, quem aprova, break-glass | Chave expirada sem procedimento |
| **Configuração** | Prompts/versões, skills, `settings.json`, flags, thresholds, `max_tokens`, cache TTL | Config só na cabeça do autor |
| **Observabilidade** | Dashboards, métricas (TTFT, tokens, cache hit, erros 429/5xx, custo), traces, alertas e thresholds | Falha silenciosa sem alerta (D3.4) |
| **Runbooks** | Por alerta: sintoma → diagnóstico → ação → escalonamento | Alerta sem runbook |
| **Degradação e fallback** | Modo degradado, fallback de modelo/região, kill switch | Sem botão de desligar agente |
| **Evals e qualidade** | Golden set, cadência, rubrica, juiz, limiares de release | Mudança de prompt sem regressão |
| **Ciclo de vida do modelo** | Data de depreciação, plano de migração, re-baseline, rollback | Surpresa no *sunset* do modelo |
| **Segurança e compliance** | Audit log, retenção, PII, residência, pentest de injeção | Sem evidência para auditoria |
| **Custo** | Budget, alertas, drivers (tokens, cache, tier), dono financeiro | Estouro sem alerta |
| **Responsabilidades** | RACI, on-call, escalonamento L1/L2/L3, contato do fornecedor | "Quem é o dono?" |
| **Mudanças** | Processo de release, canary, rollback, janela, aprovações | Deploy direto em produção |
| **Treinamento** | Walkthrough, known issues, FAQ | Conhecimento tácito |

### Premissa × dependência × runbook

- **Premissa**: condição assumida verdadeira (ex.: "documentos ≤ 50 páginas"). Se violada, o sistema degrada. Deve estar documentada **com sinal de violação** (métrica/alerta).
- **Dependência**: componente externo ao qual o sistema se acopla (MCP server de CRM, índice vetorial, IdP). Precisa de **dono, SLA, contato, plano se cair**.
- **Runbook**: passo-a-passo operacional vinculado a um **alerta**. Sem alerta, runbook não é acionado; sem runbook, alerta é ruído.

### Runbooks mínimos para um sistema Claude em produção

1. Elevação de 429 / rate limit (reduzir concorrência, ativar fila/Batch, pedir quota).
2. Latência p95 alta (checar cache hit, tamanho de contexto, tool lenta, fallback de tier).
3. Queda de qualidade (golden set, rollback de prompt/modelo, desligar tool).
4. Tool com side effect duplicado (idempotency key, reconciliação).
5. Suspeita de prompt injection / vazamento (isolar tenant, revogar credencial, preservar logs).
6. Modelo depreciado / regressão de versão (rollback para snapshot pinado, re-baseline).
7. Estouro de custo (budget guard, desabilitar rota cara, cache).
8. Rotação/expiração de segredo.
9. Kill switch / modo manual (humano assume processo).

### Sinais de handoff incompleto (o que a prova mostra)

- Diagrama sem **fluxo de erro** nem dono por componente.
- "Monitoramento: logs" — sem métrica/alerta de qualidade nem custo.
- Premissas implícitas sobre volume, tamanho de documento, idioma.
- Dependência externa citada sem contato/SLA.
- Nenhum plano para depreciação do modelo ou mudança de prompt.
- Runbook só para falha de infraestrutura; nada para falha de **qualidade**/segurança.

## Armadilhas de prova

| Armadilha | Resposta correta |
|-----------|------------------|
| Escolher "escrever mais documentação" genérica | A lacuna **específica** que bloqueia operação (ex.: runbook de 429 + alerta) |
| Tratar handoff como reunião de passagem | Artefato **versionado** e executável (runbook, dashboards, alertas) |
| Focar só em infra | Incluir qualidade, segurança, custo, ciclo de vida do modelo |
| Confundir ADR com runbook | ADR = *por que*; runbook = *como operar* |
| Ignorar dono do risco residual | Cada risco/alerta/dependência com responsável |
| Aceitar "o autor está disponível" | Operação não pode depender do autor |
| Priorizar a lacuna menos crítica | Escolher a que **bloqueia** primeiro (sem alerta/runbook para modo de falha provável) |

## Exemplo corporativo

*Seguradora Aurora* entrega assistente de sinistros ao time de operações. Pacote: diagrama + README + link do repositório. Falta: (1) premissa de volume (picos de 3× em sinistro climático) → rate limit; (2) dependência de MCP do sistema de apólices sem dono nem fallback; (3) nenhum alerta de queda de groundedness; (4) sem runbook de 429 nem kill switch; (5) modelo sem plano de migração.

Resposta de arquiteto: **bloqueio imediato** = runbook de 429/queda de qualidade + kill switch + dono do MCP. Artefatos em [`../exemplos/handoff-checklist.md`](../exemplos/handoff-checklist.md) e [`../exemplos/runbook-429-rate-limit.md`](../exemplos/runbook-429-rate-limit.md).

## Snippet: manifesto de handoff verificável (YAML)

```yaml
service: assistente-sinistros
owner: ops-seguros@aurora.example
on_call: pagerduty:aurora-claude-l1
model: {id: "claude-<snapshot-pinado>", deprecation_review: "2027-03-01"}
assumptions:
  - {id: A1, text: "pico <= 120 req/min", signal: "alert:rpm_gt_100", runbook: runbooks/429.md}
  - {id: A2, text: "documento <= 80 paginas", signal: "metric:input_tokens_p99", runbook: runbooks/contexto-grande.md}
dependencies:
  - {name: mcp-apolices, owner: time-core-seguros, sla: "99.5%", fallback: "modo consulta manual"}
  - {name: indice-vetorial, owner: plataforma-dados, sla: "99.9%", fallback: "busca por palavra-chave"}
alerts:
  - {name: groundedness_drop, threshold: "< 0.95 por 30 min", runbook: runbooks/qualidade.md}
  - {name: cost_budget_80pct, runbook: runbooks/custo.md}
kill_switch: "flag AGENT_ENABLED=false (modo manual documentado)"
evals: {golden_set: evals/golden_v12.jsonl, cadence: "a cada release + semanal"}
```

Validador rápido ([`../exemplos/handoff_lint.py`](../exemplos/handoff_lint.py)) falha se alerta/premissa não referenciar runbook.

## Checklist

- [ ] Listar 8 itens obrigatórios de um handoff Claude e a lacuna que cada omissão causa
- [ ] Distinguir premissa, dependência e runbook com 1 exemplo cada
- [ ] Escrever 3 runbooks mínimos (429, qualidade, kill switch)
- [ ] Mapear alerta ↔ runbook ↔ dono
- [ ] Identificar, num handoff dado, **qual lacuna bloqueia primeiro**

## Ver também

- [61 SLA](./61-compromissos-inviaveis.md) · [62 ADR](./62-architecture-decision-records.md) · [ESTUDO.md](./ESTUDO.md)
- D3.4 instrumentação · D3.8 confiabilidade · D4.7 migração de modelo
- Guia PT: [Exam Guide v1.1](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
