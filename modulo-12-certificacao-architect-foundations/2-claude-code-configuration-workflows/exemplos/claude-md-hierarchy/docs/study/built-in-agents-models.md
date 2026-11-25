# Built-in subagents + model aliases (prova D3)

≠ **built-in tools** (Grep/Glob/Read/Edit/Bash) — ver cheat sheet 2.5.

## Built-in subagents (runtime)

| Agent | Tools | Model default | Quando |
|-------|-------|---------------|--------|
| `Explore` | read-only (Write/Edit negados) | herda parent (Fable→Opus em alguns providers) | discovery / search sem editar |
| `Plan` | read-only | herda parent | research dentro de plan mode |
| `general-purpose` | tools de subagent (explora + age) | herda parent | multi-step com mudança de código |
| `claude` | catch-all | ordem do runtime | task genérica / background |

Explore + Plan: startup leve (sem CLAUDE.md / git snapshot) — barato e rápido.

Override: subagent **com o mesmo nome** no project/user (ex. `.claude/agents/Explore.md` + `model: haiku`) substitui o built-in. Deny: `permissions.deny` → `Agent(Explore)` ou negar tool `Agent`.

## Aliases `model:` (frontmatter de agent)

| Alias | Uso típico |
|-------|------------|
| `sonnet` | coding diário |
| `opus` | raciocínio complexo |
| `haiku` | discovery barato / simples |
| `inherit` | mesmo modelo da conversa pai |
| `opusplan` | opus no plan → sonnet na execução (modo especial) |

IDs versionados (`claude-sonnet-4-5-…`) = Messages API host (`../messages-api-host/`), **não** frontmatter Claude Code.

## Neste repo

| Artefato | Padrão |
|----------|--------|
| `.claude/skills/explore-area/` | skill → `agent: Explore` + fork |
| `.claude/agents/Explore.md` | override built-in → `model: haiku` |
| `.claude/agents/billing-explorer.md` | custom; `model: inherit` |
| `.claude/agents/code-reviewer.md` | custom; `model: sonnet` |
| `.claude/agents/deep-refactor.md` | custom; `model: opus` |

## Armadilhas de prova

- Trocar modelo **quase nunca** é o fix (timeout CI, tool errada, context flood).
- Tool errada no explore → `allowed-tools` / description / deny Write — não “usar Opus”.
- Discovery longo → Explore/fork — não encher o thread principal.
