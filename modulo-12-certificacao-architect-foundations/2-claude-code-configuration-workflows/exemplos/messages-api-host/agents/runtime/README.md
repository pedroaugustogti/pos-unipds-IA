# runtime/ — host loop + gate (não guarda policy)

| File | Role |
|------|------|
| `agent_loop.py` | `stop_reason` loop + `tool_choice` + `--role` |
| `principal.py` | Sessão JWT-like (`Principal`) |
| `hooks.py` | Gate: RBAC → refund policy |
| `executors.py` | Tool implementations |
| `demo_rbac_refund.py` | Casos reais roles × refund |
| `subagent.py` | `Task` → child loop (`billing-triage`) |
| `demo_subagent_loop.py` | Orquestrador chama `Task` no loop |

Policy/RBAC: [`../policy/`](../policy/).  
Claude Code twin: `../claude-md-hierarchy/.claude/agents/billing-triage.md`.

```powershell
py -3 agents/runtime/demo_subagent_loop.py
py -3 agents/runtime/demo_rbac_refund.py
py -3 agents/runtime/agent_loop.py --role support_l2
```
