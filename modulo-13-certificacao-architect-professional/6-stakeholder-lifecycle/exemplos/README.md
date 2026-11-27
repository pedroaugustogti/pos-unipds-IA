# Exemplos — D6 Stakeholder Communication and Lifecycle Management

Artefatos corporativos e código de apoio às skills 6.1–6.3.

| Path | Skill | O quê |
|------|-------|-------|
| [`adr-template.md`](./adr-template.md) | 6.2 | Template ADR com trade-offs + risco residual |
| [`adr-0007-superficie-assistente-contratos.md`](./adr-0007-superficie-assistente-contratos.md) | 6.2 | ADR revisado (residência vs features vs ownership) |
| [`sla-negociacao-memo.md`](./sla-negociacao-memo.md) | 6.1 | Memo de renegociação de SLA inviável |
| [`sla_composta.py`](./sla_composta.py) | 6.1 | Disponibilidade composta de cadeia de dependências |
| [`handoff-checklist.md`](./handoff-checklist.md) | 6.3 | Checklist de handoff para operações |
| [`runbook-429-rate-limit.md`](./runbook-429-rate-limit.md) | 6.3 | Runbook de rate limit |
| [`handoff.example.yaml`](./handoff.example.yaml) | 6.3 | Manifesto de handoff |
| [`handoff_lint.py`](./handoff_lint.py) | 6.3 | Valida manifesto (alerta↔runbook↔dono) |

Executar:

```bash
python sla_composta.py
python handoff_lint.py handoff.example.yaml   # requer: pip install pyyaml
```

Ver também Foundations (modulo-12) para loops/tools/Claude Code básicos.
