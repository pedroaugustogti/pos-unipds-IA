# ADR-003: Permissões de tools via YAML no repo 13

## Status

Aceito — `app/src/main/resources/config/tool-permissions.yaml`.

## Contexto

Least-privilege no runtime Java vem de `agent-core/config/tool-permissions.yaml` (não usa Claude Code CLI).

## Decisão

Declarar papéis (`lead`, `router`, `subagent_lookup`, `subagent_payment`) em YAML versionado no lab 13. `ToolPermissionPolicy` + `ToolCallbackFactory.forRole` filtram callbacks MCP antes dos hooks.

## Alternativas rejeitadas

- Parser de `settings.json` em tempo de execução — dependência frágil do formato Claude Code.
- Uma allowlist global — router receberia `process_refund`.

## Consequências

- Mitigação: `ToolPermissionPolicyTest` e deny list explícita no YAML.
- Router e subagents **nunca** expõem `process_refund` (Epic G.5).

## Referências

- `policy/ToolPermissionPolicy.java`
- Lab 11: `.claude/settings.json`, `.claude/agents/*.md`