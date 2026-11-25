# Acme — projeto Claude Code (layout oficial)

Espelho didático do [diretório `.claude`](https://code.claude.com/docs/en/claude-directory).

```text
CLAUDE.md                 # instruções de projeto (+ @import)
AGENTS.md                 # compartilhado (lido via @AGENTS.md)
CLAUDE.local.md.example   # → copiar para CLAUDE.local.md (gitignored)
.mcp.json                 # MCP do time
.gitignore

.claude/
  settings.json           # permissions + hooks (enforced)
  settings.local.json.example
  agents/                 # subagents (*.md)
  skills/<name>/SKILL.md
  commands/*.md           # slash commands
  rules/*.md              # rules (+ paths:)
  hooks/                  # scripts Pre/PostToolUse…
  output-styles/*.md
  workflows/*.js          # dynamic workflows

apps/                     # código do monorepo
mcp/                      # servers referenciados por .mcp.json
docs/                     # @import + study/
ci/                       # prompts/schema do workflow GitHub
.github/workflows/        # claude -p CI (prova 3.6)
```

**Não** vive aqui: host Messages API → [`../messages-api-host/`](../messages-api-host/).

## Mapa prova ↔ arquivos

| Tema | Onde |
|------|------|
| Hierarquia CLAUDE / layers | `CLAUDE.md`, `docs/study/claude-layers.md` |
| Coverage map antes de Task | `CLAUDE.md` § Orchestration + `docs/orchestration-coverage-map.md` |
| Skills + `context: fork` + `allowed-tools` | `.claude/skills/` |
| Skill + 1 MCP | `.claude/skills/billing-order-lookup/` → só `mcp__billing-api__lookup_order` |
| Skill brief anti-overlap | `.claude/skills/subagent-brief/` → template `Task.prompt` |
| Commands + `allowed-tools` | `.claude/commands/ship-check.md` |
| Subagents + `model:` | `.claude/agents/` + `docs/study/built-in-agents-models.md` |
| AgentDefinition (filesystem) | `.claude/agents/billing-triage.md` (spec) · API twin prompt: `../messages-api-host/agents/prompts/billing-triage.md` |
| Path rules | `.claude/rules/testing-files.md` |
| Permissions / hooks | `.claude/settings.json`, `.claude/hooks/` |
| MCP | `.mcp.json`, `mcp/` |
| CI `-p` / json-schema / PREV | `.github/workflows/` + `ci/` |
| Sessions resume/fork/manifest | `docs/examples/sessions/` (estudo; não é surface do Code) |

```powershell
# CI gate sample
py -3 ci/gate_reviews.py ci/sample-ok.json

# Sessions (estudo)
py -3 docs/examples/sessions/03-manifest/get_session_by_manifest.py `
  docs/examples/sessions/03-manifest/sample-export/manifest.json
```
