# Exemplos — 04-evaluation-testing-optimization

Artefatos e código de apoio ao D4. Python 3.10+ (stdlib); sem chave de API (modelos simulados).

| Path | Obj | O quê |
|------|-----|-------|
| [`eval_harness.py`](./eval_harness.py) | 4.1 · 4.2 · 4.4 | Split tune/test por hash, N trials, graders por código, fatias, bootstrap pareado, gate de release |
| [`cases/refund-support.jsonl`](./cases/refund-support.jsonl) | 4.1 · 4.2 | 30 casos (accuracy, groundedness, security, safety; pt/en/es) |
| [`judge-rubric.yaml`](./judge-rubric.yaml) | 4.3 | Rubrica de judge: critério único, âncoras, anti-bias, calibração, drift |
| [`trace_triage.py`](./trace_triage.py) + [`traces/`](./traces/) | 4.5 | Triagem prompt / retrieval / alucinação / tool / subagente / modelo |
| [`cache_telemetry.py`](./cache_telemetry.py) | 4.6 | Cache hit rate, diagnóstico, gate de piso de qualidade |
| [`model-migration-plan.yaml`](./model-migration-plan.yaml) | 4.7 | Pin / retune / re-baseline / adiar; rollout e rollback |
| [`casos-corporativos.md`](./casos-corporativos.md) | 4.1–4.7 | 7 casos corporativos com diagnóstico e armadilha |

## Rodar

```powershell
python eval_harness.py --set tune
python eval_harness.py --set test --trials 5
python trace_triage.py
python cache_telemetry.py
```

Para API real: implementar `call_model` com o SDK Anthropic usando **ID de modelo pinado**; ler a chave de variável de ambiente.

Ver também Foundations (modulo-12) para loops/tools/Claude Code básicos.
