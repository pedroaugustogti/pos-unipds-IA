# agents/ — Messages API / Agent SDK (not Claude Code CLI)

| Path | Role |
|------|------|
| `runtime/` | Host loop (`stop_reason`, `tool_choice`, hooks) |
| `tools/support_tools.py` | Support `tools[]` |
| `tools/research_tools.py` | Research `tools[]` stubs |
| `tools/research_allowed.py` | `allowedTools` per role |
| `prompts/` | Subagent briefs + `@import` research conventions |

MCP for IDE: `../mcp/` + `../.mcp.json.example`.

```powershell
py -3 agents/runtime/agent_loop.py
```
