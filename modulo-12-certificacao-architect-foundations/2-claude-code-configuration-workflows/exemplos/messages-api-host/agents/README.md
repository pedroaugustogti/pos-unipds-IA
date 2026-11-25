# agents/ — Messages API / Agent SDK (not Claude Code CLI)

| Path | Role |
|------|------|
| `policy/` | Refund limits + RBAC |
| `runtime/` | Host loop + PreToolUse gate + principal |
| `runtime/subagent.py` | Child loop spawned by tool `Task` |
| `runtime/demo_subagent_loop.py` | Orchestrator → `Task(billing-triage)` |
| `tools/` | `tools[]` schemas |
| `prompts/` | Subagent briefs (`billing-triage.md`, …) |

Claude Code twin: [`../claude-md-hierarchy/.claude/agents/billing-triage.md`](../claude-md-hierarchy/.claude/agents/billing-triage.md)

```powershell
py -3 agents/runtime/demo_subagent_loop.py
py -3 agents/runtime/agent_loop.py --role support_l2
py -3 agents/runtime/demo_rbac_refund.py
```
