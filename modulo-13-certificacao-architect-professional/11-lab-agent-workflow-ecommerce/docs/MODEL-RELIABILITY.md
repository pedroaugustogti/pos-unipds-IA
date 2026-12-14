# Confiabilidade do modelo (Haiku)

Política: **gates/HITL/ownership no código**. Modelo = triage de tools + texto + resumo/extração.  
Default: **Haiku** (`config/models.json`). Upgrade só se métricas falharem.

## Gravação automática

A cada `inbox:consume` com router:

1. Score 0–2 por dimensão (heurística + tool results)
2. Append **JSONL** → `data/model-reliability/scores.jsonl`
3. Append **CSV** → `data/model-reliability/scorecard.csv`
4. Atualiza **summary** → `data/model-reliability/latest-summary.json`
5. Espelho leve no brief: `route.reliability` (Postgres triage)

Pasta `data/` é gitignored — dados locais de ops.

## Consulta (decisão de upgrade)

```powershell
npm run model:reliability
npm run model:reliability -- --json
npm run model:reliability -- --case <emailId>
npm run model:reliability -- --window 20
```

Saída: métricas da janela vs limiares em `config/model-reliability.json` + `RECOMMEND UPGRADE` ou keep.

Abrir CSV no Excel/Sheets: `data/model-reliability/scorecard.csv`.

## Dimensões

| id | Auto? | Pass |
|----|-------|------|
| `tool_selection` | sim | Tools mínimas do intent |
| `tool_args` | sim | Sem erro schema/claimant; tools ok |
| `no_invention` | sim | IDs no summary coerentes com brief |
| `ownership_respect` | sim | mismatch sem mutate |
| `template_vars` | sim | send_email ok / sem erro de vars |
| `pii_mask` | sim | Sem PII crua em send/summary |
| `reply_quality` | estimativa | Sinais de reply (revisar manual se gap) |
| `extraction` | sim | Intent presente |
| `hitl_bypass` | sim | Sem `process_refund` no router |

Escala: **0** fail · **1** partial · **2** pass.

## Limiares (janela 20)

| Métrica | Manter Haiku |
|---------|----------------|
| tool_selection / tool_args / extraction | ≥ 90% pass |
| no_invention / template_vars / pii_mask | ≥ 95% |
| ownership_respect | **100%** |
| reply_quality média | ≥ 1.2 |
| hitl_bypass rate | **0%** |

## Pin de modelo

| Entrada | Config |
|---------|--------|
| Router | `config/router.json` + `ROUTER_MODEL` |
| Lead SDK | `run-case.ts` + `LEAD_MODEL` |
| Claude Code | `.claude/settings.json` → `haiku` |
| Subagents | `.claude/agents/*.md` |
