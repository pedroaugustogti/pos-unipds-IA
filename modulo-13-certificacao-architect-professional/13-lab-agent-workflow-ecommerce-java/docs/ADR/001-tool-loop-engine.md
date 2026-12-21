# ADR-001: Loop de tools manual (`ToolLoopEngine`)

## Status

Aceito (implementado em `app` → `com.acme.lab.agent.ToolLoopEngine`).

## Contexto

O runner Node legado usava controle explícito do histórico de mensagens, gate HITL em `process_refund`, compactação de resultados de tools e auditoria por turno (`llm.turn`, tools chamadas).

Spring AI oferece `ChatClient` com advisor de tool-calling automático. Esse caminho esconde o momento em que tools executam e dificulta:

- Negar `process_refund` antes do MCP (dry-run / HITL)
- Hooks pré/pós tool (`RefundPreToolHook`, `SendEmailPolicyHook`, `McpAuditToolHook`)
- Garantir integridade `tool_use` / `tool_result` (`ToolConversationIntegrity`)
- Registrar usage e custo por turno no JSON de caso e no `sdk-runner.jsonl`

## Decisão

Usar **`ChatModel` + `ToolCallingManager`** em loop explícito, parametrizado por `ToolLoopRequest` (canal, system prompt, max turns, compactação).

`LeadToolLoop`, `RouterTriageEngine` e `SubagentRunner` são fachadas finas sobre o mesmo motor.

## Alternativas rejeitadas

| Alternativa | Motivo |
|-------------|--------|
| `ChatClient` com tool advisor auto-registrado | Gate e hooks depois do delegate; histórico menos previsível |
| Anthropic Java SDK direto para tudo | Duplicaria integração Spring AI MCP; SDK reservado para casos avançados |

## Consequências

- **Positivo:** Comportamento observável equivalente; debug por `lab.channel` e fases de audit.
- **Positivo:** Um único lugar para max turns, subtype (`success` / `max_turns` / `history_integrity`).
- **Negativo:** Mais código de manutenção que o advisor automático.
- **Testes:** `ToolConversationIntegrityTest`; loops testáveis com `ChatModel` fake (estratégia em IMPLEMENTATION-PLAN §8).

## Referências

- `app/.../agent/ToolLoopEngine.java`
- Lab 11: `sdk/src/run-case.ts`, `sdk/hooks.ts`
- [DEBUGGING.md](../DEBUGGING.md)