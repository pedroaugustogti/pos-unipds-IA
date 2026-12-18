# ADR-003: Permissões de tools via YAML no repo 13

## Status

Aceito — `app/src/main/resources/config/tool-permissions.yaml`.

## Contexto

No lab 11, least-privilege vem de `.claude/settings.json` (allow/deny) e de definições de subagent. O runtime Java **não** usa Claude Code CLI.

## Decisão

Declarar papéis (`lead`, `router`, `subagent_lookup`, `subagent_payment`) em YAML versionado no lab 13. `ToolPermissionPolicy` + `ToolCallbackFactory.forRole` filtram callbacks MCP antes dos hooks.

## Alternativas rejeitadas

- Parser de `settings.json` em tempo de execução — dependência frágil do formato Claude Code.
- Uma allowlist global — router receberia `process_refund`.

## Consequências

- Drift possível vs lab 11; mitigação: testes de contrato (`ToolPermissionPolicyTest`) e checklist manual de deny list.
- Router e subagents **nunca** expõem `process_refund` (Epic G.5).

## Referências

- `policy/ToolPermissionPolicy.java`
- Lab 11: `.claude/settings.json`, `.claude/agents/*.md`