# runtime/

| File | Role |
|------|------|
| `agent_loop.py` | `stop_reason` loop + `tool_choice` |
| `hooks.py` | PreToolUse / PostToolUse (API host) |
| `executors.py` | Tool implementations |

CLI Bash hooks live in `../../.claude/hooks/` — different surface.

```powershell
py -3 agents/runtime/agent_loop.py
```
