# Guia — `.claude/settings.json` (Acme)

JSON sem comentários. Este guia explica o que está no arquivo.

## permissions

| Campo | Papel |
|-------|--------|
| `allow` | Roda sem perguntar |
| `ask` | Sempre confirma (mesmo em modes liberais) |
| `deny` | Bloqueia (Read/Edit/Write/Bash/MCP) |
| `defaultMode` | Ex.: `acceptEdits` |
| `disableBypassPermissionsMode` | `disable` = sem bypass org |
| `additionalDirectories` | Paths extras de file access |

### Sintaxe de regra (exemplos no settings)

```text
Bash(pnpm *)
Bash(git push --force *)
Read(./.env)
Read(./secrets/**)
Edit(apps/billing/pricing/**)
Write(apps/web/**)
Agent(billing-explorer)
Skill(pr-summary)
mcp__jira__*
mcp__billing-api__process_refund
WebFetch(*)
Grep(**)
```

## hooks (eventos cobertos)

`SessionStart` · `SessionEnd` · `Setup` · `UserPromptSubmit` · `UserPromptExpansion` ·  
`PreToolUse` · `PermissionRequest` · `PermissionDenied` · `PostToolUse` · `PostToolUseFailure` · `PostToolBatch` ·  
`Notification` · `SubagentStart` · `SubagentStop` · `TaskCreated` · `TaskCompleted` ·  
`Stop` (command + **prompt**) · `StopFailure` · `TeammateIdle` ·  
`InstructionsLoaded` · `ConfigChange` · `CwdChanged` · `DirectoryAdded` · `FileChanged` ·  
`WorktreeCreate` · `WorktreeRemove` · `PreCompact` · `PostCompact` ·  
`PreModelSwitch` · `PostModelSwitch` · `Elicitation` · `ElicitationResult` · `MessageDisplay`

### Tipos de hook

| `type` | Uso |
|--------|-----|
| `command` | Script; exit `2` em PreToolUse = block |
| `prompt` | LLM avalia (ex.: Stop) |

### Scripts

| Script | Evento |
|--------|--------|
| `hooks/block_dangerous.py` | PreToolUse Bash → block |
| `hooks/post_edit_hint.py` | PostToolUse Edit\|Write |
| `hooks/log_event.py` | Observabilidade (exit 0) |

## Outros blocos

| Key | Papel |
|-----|--------|
| `env` | Env vars da sessão |
| `sandbox` | FS write + network allowlist |
| `plansDirectory` | Onde guardar plans |
| `extraKnownMarketplaces` / `enabledPlugins` | Plugins do time |

## Escopos

| Arquivo | Quem |
|---------|------|
| `.claude/settings.json` | Time (git) — **este** |
| `.claude/settings.local.json` | Pessoal (gitignore) |
| `~/.claude/settings.json` | User global |

Override pessoal: criar `settings.local.json` (não commitado).
