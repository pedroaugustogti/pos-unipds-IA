# agents/ — Messages API / Agent SDK (not Claude Code CLI)

| Path | Role |
|------|------|
| `policy/` | Refund limits + RBAC |
| `runtime/` | Host loop + PreToolUse gate + principal |
| `tools/` | `tools[]` schemas |
| `prompts/` | Subagent briefs |

Claude Code project: [`../claude-md-hierarchy/`](../claude-md-hierarchy/).

```powershell
py -3 agents/runtime/agent_loop.py --role support_l2
py -3 agents/runtime/demo_rbac_refund.py
```
