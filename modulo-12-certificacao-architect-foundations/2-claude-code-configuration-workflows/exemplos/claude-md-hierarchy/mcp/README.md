# mcp/ — Claude Code MCP servers

Registered in `/.mcp.json` (see `.mcp.json.example`). Secrets via `${VAR}`.

| Path | Role |
|------|------|
| `billing-server.js` | Stub catalog for billing MCP tools (IDE) |
| (jira) | External `npx` server |

Support HTTP agents use `agents/tools/support_tools.py` — separate channel from MCP.
