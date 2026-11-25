# Acme monorepo (simulação corporativa + gaps de prova D3)

```text
CLAUDE.md · AGENTS.md · CLAUDE.local.md · .mcp.json
.claude/
  agents/ skills/ commands/ rules/ hooks/ workflows/ output-styles/
  skills/explore-area/     # agent: Explore + context: fork
  agents/Explore.md        # override built-in → model: haiku
  agents/{billing-explorer,code-reviewer,deep-refactor}.md  # inherit|sonnet|opus
  rules/testing-files.md   # paths: **/*.test.ts
.github/workflows/claude-pr-review.yml   # -p, json-schema, multi-pass
ci/                      # prompts, schema, gate, PREV findings
docs/claude-layers.md    # Managed → User → Project → Local → Directory
docs/built-in-agents-models.md  # Explore/Plan/GP + aliases model:
sessions/                # 01 --resume · 02 --fork-session · 03 manifest→resume
agents/                  # API host (≠ .claude/agents)
apps/ · mcp/ · docs/
```

## Prova 3.6 (CI)

| Padrão | Onde |
|--------|------|
| `claude -p` | `.github/workflows/claude-pr-review.yml` |
| `--output-format json` + `--json-schema` | mesmo workflow + `ci/finding-schema.json` |
| PREV findings | `ci/PROMPT_*.md` + artifact Pass A → B |
| Sessão nova | jobs `security` e `correctness` separados (sem `--resume`) |
| Gate | `ci/gate_reviews.py` |

## Outros gaps cobertos

| Padrão | Onde |
|--------|------|
| Path rule testes | `.claude/rules/testing-files.md` |
| Explore + fork | `.claude/skills/explore-area/SKILL.md` |
| `allowed-tools` skill | `.claude/skills/pr-summary/SKILL.md` |
| `allowed-tools` command | `.claude/commands/ship-check.md` |
| Built-in agents + `model:` | `docs/built-in-agents-models.md` + `.claude/agents/` |
| User vs project | `docs/claude-layers.md` |
| `--resume` / fork / manifest | `sessions/01-resume` · `02-fork` · `03-manifest` |

```powershell
py -3 agents/runtime/agent_loop.py
py -3 ci/gate_reviews.py ci/sample-ok.json  # se criar fixture
py -3 sessions/03-manifest/get_session_by_manifest.py sessions/03-manifest/sample-export/manifest.json
```
