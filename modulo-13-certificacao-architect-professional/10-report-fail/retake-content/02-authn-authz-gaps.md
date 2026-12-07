# P0.02 — AuthN/AuthZ: gaps de segurança (**0%**)

> Skill **3.2** · Conteúdo: [`../../03-integration/conteudo/32-authn-authz.md`](../../03-integration/conteudo/32-authn-authz.md) · Least privilege: [`31-least-privilege-tools.md`](../../03-integration/conteudo/31-least-privilege-tools.md)

## Por que zerou

Prova distingue **AuthN** (quem) × **AuthZ** (o quê) e pede gap concreto: segredo no contexto, token passthrough, confused deputy, OBO ausente, auth só no prompt.

## Cola de decisão

| Sintoma no cenário | Gap | Fix |
|--------------------|-----|-----|
| API key no system / tool retorna `.env` | Segredo no contexto do modelo | Credencial **server-side**; nunca no prompt |
| MCP/proxy repassa Bearer do cliente | Token passthrough | Token emitido **para o server** (audience) |
| Agente tem admin; age “pelo usuário” sem checar | Confused deputy | Autorizar no recurso **em nome do usuário** (OBO) |
| “Nunca delete” só no system prompt | AuthZ não enforceable | Deny no host/API + tool sem delete |
| Um service account para todos os tenants | Escopo excessivo | Identidade/credencial por agente ou sessão |
| Logs com Authorization header | Exfiltração via telemetria | Redaction antes de export |

## Três identidades

```text
Usuário ──delegação──▶ Agente ──credencial escopada──▶ Tool/MCP ──OBO──▶ Recurso
```

Cada salto: autentica · **reduz** escopo · audita (`user_id` + `agent_id`).

## Armadilhas

- Responder “colocar API key no Claude” como setup
- Achar que prompt de política = AuthZ
- Ignorar MCP: **proibido** token passthrough

## Autoteste

1. AuthN vs AuthZ em uma frase cada.
2. Por que subagente sem `tools:` explícito é risco de AuthZ?
3. Onde enforce: prompt, host, ou recurso?

## Ligação

3.1 bloat · 5.2 injection · 5.4 HITL em ações irreversíveis · 7.2 permission modes
