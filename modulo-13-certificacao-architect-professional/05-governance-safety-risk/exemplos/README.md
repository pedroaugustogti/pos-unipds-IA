# Exemplos — 05-governance-safety-risk

Artefatos e código de apoio ao D5. Python 3.10+ (stdlib); sem API; dados sintéticos.

| Path | Obj | O quê |
|------|-----|-------|
| [`hitl_gate_workflow.py`](./hitl_gate_workflow.py) | 5.4 | Workflow de 6 passos (Amostra 3): gate só no billing, aprovação ligada ao hash da ação, e-mail travado, idempotência, audit |
| [`hitl-policy.yaml`](./hitl-policy.yaml) | 5.4 | Política declarativa de HITL (reversibilidade + stakes) |
| [`injection_defense.py`](./injection_defense.py) | 5.1 · 5.2 | 7 camadas contra injeção indireta: privilégio mínimo, leitor/ação, egress, validação, HITL, delimitação, detecção |
| [`risk-register.yaml`](./risk-register.yaml) | 5.3 | Registro ranqueado por exposição (quota, supply-chain, falhas) |
| [`compliance-controls-map.yaml`](./compliance-controls-map.yaml) | 5.5 | Obrigação → controle → evidência (residência, ZDR, PII, audit, tenant) |
| [`bias_disparity_check.py`](./bias_disparity_check.py) | 5.6 | Taxas por grupo, IC, contrafactual, composição do set |
| [`casos-corporativos.md`](./casos-corporativos.md) | 5.1–5.6 | 6 casos com análise, controles e armadilhas |

## Rodar

```powershell
python hitl_gate_workflow.py
python injection_defense.py
python bias_disparity_check.py
```

Ver também Foundations (modulo-12) para loops/tools/Claude Code básicos e [`04-evaluation-testing-optimization/exemplos`](../../04-evaluation-testing-optimization/exemplos/) para harness de eval.
