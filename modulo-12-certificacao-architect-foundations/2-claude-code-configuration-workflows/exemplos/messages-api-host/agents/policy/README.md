# policy/ — regras de negócio (fora do runtime)

| Arquivo | Papel |
|---------|--------|
| `refund_v3.yaml` + `refund.py` | Limites de amount / HITL / verified |
| `roles.yaml` + `roles.py` | **RBAC** roles → permissions → tools |

Claude Agent SDK: hooks no host; policy/RBAC = config da app.  
≠ `.claude/settings.json` allow/deny (isso é Claude Code CLI).

## Caso real — refund + roles

```text
JWT/session → Principal(role)
     ↓
tools[] filtrado por role (hot-set)
     ↓
Modelo pede process_refund
     ↓
PreToolUse gate:
  1) can_invoke(tool, principal)     ← RBAC
  2) evaluate_refund(amount, case)   ← policy amount
     ↓
allow | deny | redirect escalate_to_human
```

| Role | Pode |
|------|------|
| `support_l1` | `lookup_order`, `escalate_to_human` — **não** `process_refund` |
| `support_l2` | + `process_refund` (ainda passa por refund_v3) |
| `finance_approver` | + `refunds:approve_hitl` |
| `readonly_bot` | só `lookup_order` |

```powershell
py -3 agents/runtime/demo_rbac_refund.py
py -3 agents/runtime/agent_loop.py   # default principal = support_l2
```
