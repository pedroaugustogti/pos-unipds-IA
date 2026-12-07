# 3.2 — Postura de AuthN/AuthZ

> **CCAR-P · D3 Integration (21%) · Skill 3.2**
> Fontes: Exam Guide v1.1 · [MCP — Authorization](https://modelcontextprotocol.io/specification/2025-06-18/basic/authorization) · [MCP — Security Best Practices](https://modelcontextprotocol.io/specification/2025-06-18/basic/security_best_practices) · [Claude Code — IAM/permissões](https://docs.anthropic.com/en/docs/claude-code/iam) · [Claude Code — Security](https://docs.anthropic.com/en/docs/claude-code/security) · [Anthropic — Mitigate jailbreaks & prompt injections](https://docs.anthropic.com/en/docs/test-and-evaluate/strengthen-guardrails/mitigate-jailbreaks)

## Objetivo

Identificar **exposição de credenciais** e **escalonamento de privilégio** em uma arquitetura agentic e especificar mitigações concretas.

- **AuthN** — quem é o chamador (usuário, agente, serviço)?
- **AuthZ** — o que esse chamador pode fazer, em qual recurso, em nome de quem?

## Conceitos

### Onde credenciais vazam em sistemas agentic

| Vetor | Como ocorre | Mitigação |
|-------|-------------|-----------|
| **Segredo no prompt/contexto** | API key colada no system prompt, retornada por tool (`env`, `cat .env`) → vai para logs, traces, cache | Nunca colocar segredo no contexto; tool injeta credencial **server-side** |
| **Segredo em logs/traces** | Instrumentação grava args/resultados brutos | Redação (redaction) antes de exportar telemetria |
| **Config MCP versionada** | `mcp.json` com token em texto claro no repo | Variáveis de ambiente / secret manager; `${ENV_VAR}` expansion |
| **Token passthrough** | MCP server repassa o token do cliente a API downstream | **Proibido pela spec MCP** — server deve usar token próprio/emitido para ele (audience binding) |
| **Credencial compartilhada** | Um service account "god" para todos os agentes/usuários | Identidade por agente/sessão; credencial escopada e curta |
| **Exfiltração via prompt injection** | Conteúdo externo instrui agente a enviar dados/segredos para URL | Allowlist de egress; separar leitura de conteúdo não confiável de tools com egress |
| **Segredo em argumentos de CLI** | `curl -H "Authorization: Bearer ..."` visível em history/ps | Credential helpers, stdin, env |

### Escalonamento de privilégio

| Padrão | Descrição | Mitigação |
|--------|-----------|-----------|
| **Confused deputy** | Agente/MCP server tem privilégio maior que o usuário e o usa por ele sem checar | Autorização **no recurso em nome do usuário** (OBO / token exchange); checar permissões do *usuário final* |
| **Prompt injection → tool de alto privilégio** | Conteúdo não confiável aciona `delete`/`send` | Least-privilege ([3.1](./31-least-privilege-tools.md)), gate humano em ações irreversíveis, separação de contextos |
| **Subagente herda tudo** | Worker sem allowlist herda tools/permissões do pai | `tools:` explícito por subagente |
| **Scope creep OAuth** | Pedir `*`/admin scope "para facilitar" | Scopes mínimos; step-up incremental |
| **Autorização só no cliente** | Checagem no prompt/UI, backend aceita tudo | Enforce **no servidor/recurso** (RBAC/ABAC, row-level security) |
| **Tokens de longa vida** | PAT eterno com acesso amplo | TTL curto, rotação, refresh, revogação |

### Autenticação em MCP (resumo prático)

- **stdio**: servidor local — credenciais vêm do ambiente do processo; não há OAuth.
- **HTTP (Streamable HTTP)**: OAuth 2.1 — o MCP server é um **resource server**; cliente obtém token de um authorization server; **PKCE** obrigatório; `resource` parameter (RFC 8707) para audience binding; servidor **valida audience**.
- **Proibido**: aceitar token que não foi emitido para o próprio servidor (*token passthrough*).
- **Confused deputy em proxies OAuth**: exigir consentimento por cliente, validar `redirect_uri`, `state`.

### Modelo mental: três identidades

```
Usuário final ──(delegação)──▶ Agente ──(credencial própria, escopada)──▶ Tool/MCP ──(OBO / token exchange)──▶ Recurso
```

Cada salto: **autentica**, **reduz** (nunca amplia) o escopo, **registra** (audit com `user_id` + `agent_id`).

### Defesa em profundidade para agentes

1. Credenciais fora do contexto do modelo.
2. Credencial mínima por tool (scope read-only vs write).
3. Autorização por usuário final no recurso.
4. Gate humano em ações de alto stakes/irreversíveis.
5. Allowlist de rede/egress; sandbox para execução de código.
6. Audit log imutável; redaction em telemetria.
7. Rotação e TTL curto.

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| "Instruir o modelo a não revelar a chave" | Se a chave está no contexto, pode vazar; remova do contexto |
| Passar o token do usuário direto ao backend downstream (passthrough) | Viola a spec MCP; quebra audience e auditoria |
| Um token admin único "para simplicidade" | Qualquer injection vira admin |
| Confiar em checagem de permissão no prompt | Não enforceable; fazer no recurso |
| Criptografar o segredo mas colocá-lo no `tools` result | Ainda entra no contexto/logs |
| Resolver "credencial exposta" apenas rotacionando | Precisa também remover a causa (vetor) |
| Tratar stdio e HTTP MCP com o mesmo modelo de auth | Transportes têm modelos distintos |

**Heurística:** exposição de credencial → **tirar do contexto/telemetria e injetar no servidor**; escalonamento → **autorizar no recurso em nome do usuário com escopo menor**.

## Exemplo corporativo

**Seguradora — agente de sinistros com MCP para ERP:**

- *Achado:* MCP server do ERP usa service account `erp_admin`; token fica em `mcp.json` no repo; logs de traces gravam payload completo (inclui CPF e token).
- *Riscos:* credencial exposta; qualquer prompt injection via anexo de sinistro (PDF) aciona operações admin; falta de rastreio por usuário.
- *Mitigações:*
  1. Segredo em secret manager; `mcp.json` referencia `${ERP_TOKEN}`.
  2. Server MCP passa a validar token de usuário (audience = próprio server) e faz **token exchange** para ERP com scope `claims:read claims:update` limitado ao analista.
  3. Row-level security: analista só vê sinistros da sua carteira.
  4. Redaction de CPF/token no exporter OTel.
  5. Gate humano para `approve_payout` > limite.
  6. Egress allowlist (apenas domínios ERP/KB).

Código de allowlist/validação: [`exemplos/mcp-least-privilege-server.md`](../exemplos/mcp-least-privilege-server.md).

```ts
// Redaction antes de exportar span/log
const SECRET = /(sk-[A-Za-z0-9_-]{16,}|Bearer\s+[A-Za-z0-9._-]+|\b\d{3}\.\d{3}\.\d{3}-\d{2}\b)/g;
export const redact = (s: string) => s.replace(SECRET, "[REDACTED]");
```

## Checklist

- [ ] Listo 5 vetores de vazamento de credencial em agentes
- [ ] Explico confused deputy e token passthrough e por que MCP proíbe passthrough
- [ ] Sei onde enforce AuthZ (recurso/servidor, não prompt)
- [ ] Especifico mitigação para exposição + escalonamento no mesmo cenário
- [ ] Diferencio auth em stdio × HTTP

## Ver também

- [3.1 Least-privilege](./31-least-privilege-tools.md) · [3.6 Mecanismo de conexão](./36-mecanismo-conexao.md) · [3.4 Instrumentação](./34-instrumentacao-monitoramento.md)
- [ESTUDO.md](./ESTUDO.md)
- Exemplo: [mcp-least-privilege-server.md](../exemplos/mcp-least-privilege-server.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
