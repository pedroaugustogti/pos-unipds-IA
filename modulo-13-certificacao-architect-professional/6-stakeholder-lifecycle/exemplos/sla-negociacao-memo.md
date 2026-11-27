---
para: Diretoria Comercial; Jurídico; Cliente PJ (Banco Contoso)
de: Arquitetura de Soluções — Time Claude
data: 2026-12-07
assunto: Renegociação das cláusulas de SLA do Assistente de Conciliação (v0.9 → v1.0)
---

# Memo — Renegociação de SLA do Assistente de Conciliação

## Resumo executivo

Cinco das sete cláusulas propostas **não podem ser cumpridas pela arquitetura** como escritas. Propomos reformulações que preservam o objetivo de negócio (conciliar sem erro material, com resposta rápida e continuidade) e adicionam mecanismos mensuráveis e auditáveis.

## Análise cláusula a cláusula

| # | Cláusula original | Por que é inviável | Proposta | Mecanismo / evidência |
|---|-------------------|--------------------|----------|------------------------|
| 1 | "100% das conciliações corretas" | Saída do modelo é probabilística; não há prova formal de correção | **≥ 97%** de conciliações corretas no golden set (400 casos); divergência > R$ 10 mil → **revisão humana** | Eval a cada release + semanal; relatório mensal |
| 2 | "Resposta em ≤ 3 s sempre" | Fluxo com 4 tool calls; p99 afetado por retry/429 | **TTFT p95 ≤ 1,5 s**; resposta completa p95 ≤ 8 s; tarefas > 15 s → assíncronas com notificação | OTel traces; dashboard compartilhado |
| 3 | "Disponibilidade 99,99%" | Cadeia API × ERP × BD ≈ 99,5% | **99,5%** mensal; modo degradado (consulta sem sugestão) conta como disponível | Cálculo composto (anexo `sla_composta.py`); alerta de modo degradado |
| 4 | "Modelo mais recente sempre" | Conflita com validação regulatória e regressões | **Snapshot pinado**; migração com 30 dias de aviso e re-baseline de evals | Calendário de depreciação; gate de release |
| 5 | "Sem limite de volume" | Rate limits e capacidade regional | **Até 120 req/min** sustentado; picos 3× com fila; acima disso, degradação controlada | Capacity plan; teste de carga trimestral |
| 6 | "Dados nunca saem do país" | Depende da superfície e da região; ZDR não prova residência | Implantação na **superfície X, região Y**; escopo: inputs, logs, backups | Atestação da nuvem; teste de egress |
| 7 | "Agente age sem aprovação" | Ações irreversíveis exigem controle | **HITL somente** em lançamentos acima de R$ 50 mil e estornos | Política de gates + audit log |

## Compromissos que **podemos** assumir

- Métricas definidas, medidas por terceiro verificável (traces + eval).
- Crédito de serviço escalonado por violação (1–3 níveis) + **RCA em 5 dias úteis**.
- Exclusões explícitas: indisponibilidade do provedor de modelo (crédito conforme SLA upstream), manutenção comunicada com 5 dias úteis, entradas fora do escopo (ex.: documentos > 80 páginas).
- Plano de fallback: tier alternativo, região secundária, kill switch com modo manual.

## Riscos residuais da proposta

| Risco | Mitigação | Dono |
|-------|-----------|------|
| Cliente rejeita 97% | Mostrar histórico de eval e custo marginal de cada ponto percentual | Comercial + Arquitetura |
| Pico acima de 3× | Cláusula de capacidade + notificação com 24 h | Operações |

## Decisão solicitada

Aprovar o texto v1.0 até 2026-12-14. Sem aprovação, as cláusulas 1–3 permanecem **bloqueantes** para assinatura (risco legal de descumprimento por design).

## Anexos

- `sla_composta.py` (cálculo) · ADR-0007 · `handoff-checklist.md`
