# Messages API host (≠ Claude Code)

Didactic Agent SDK / Messages API lab: `stop_reason`, `tool_choice`, PreToolUse gate, RBAC, refund policy.

Claude Code project lives in sibling `../claude-md-hierarchy/`.

```powershell
cd messages-api-host
py -3 agents/runtime/agent_loop.py --role support_l2
py -3 agents/runtime/demo_rbac_refund.py
```
