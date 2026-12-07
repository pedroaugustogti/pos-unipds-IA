# 3.1 — Least-privilege em tools

> **CCAR-P · D3 Integration (21%) · Skill 3.1**
> Fontes: Exam Guide v1.1 · [Anthropic — Writing tools for agents](https://www.anthropic.com/engineering/writing-tools-for-agents) · [Anthropic — Tool use](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/overview) · [Claude Code — Subagents](https://docs.anthropic.com/en/docs/claude-code/sub-agents) · [Claude Code — Permissões (IAM)](https://docs.anthropic.com/en/docs/claude-code/iam) · [MCP — Tools](https://modelcontextprotocol.io/specification/2025-06-18/server/tools)

## Objetivo

Dado um agente/subagente com um conjunto de tools, decidir o que **remover**, **restringir** ou **substituir** por um padrão de acesso eficiente em contexto, de forma que o agente tenha o **menor footprint** (permissão + tokens) capaz de cumprir a tarefa.

Dois eixos do mesmo princípio:

1. **Segurança** — blast radius mínimo: tool que não existe não pode ser abusada nem sofrer prompt injection.
2. **Contexto/acurácia** — cada definição de tool consome tokens e aumenta a ambiguidade de seleção; muitas tools sobrepostas degradam a escolha correta.

## Conceitos

### As três alavancas

| Alavanca | Quando usar | Exemplo |
|----------|-------------|---------|
| **Remover** | Tool não é necessária à tarefa do agente/subagente | Subagente "revisor de PR" não precisa de `bash` nem `write_file` |
| **Restringir** | Capacidade necessária, mas escopo amplo demais | `run_sql(query)` livre → `run_sql` somente `SELECT`, conexão read-only, schema allowlist |
| **Substituir** | Tool genérica/bloated com saída enorme ou múltiplos modos | `fetch_page` retornando 200 KB HTML → `search_docs(query, top_k)` + `read_section(id)` |

### Tools "bloated" — sintomas

- Descrição longa com muitos modos (`action: "read" | "write" | "delete" | ...`) → o modelo escolhe modo errado.
- Retorno não paginado / sem filtro (dump de tabela, log completo) → estoura contexto.
- Parâmetros livres (`path`, `url`, `sql`, `command`) sem allowlist → superfície de injection.
- Sobreposição funcional (`search_customer`, `find_customer`, `lookup_customer`) → seleção ambígua.
- Tool com credencial de **admin** quando o agente só lê.

### Enforcement: onde o controle vive

| Camada | Enforceable? | Notas |
|--------|:------------:|-------|
| Prompt ("nunca delete") | ❌ | Preferência, não controle |
| Lista de tools passada à API (`tools=[...]`) | ✅ | Modelo só vê/chama o que foi declarado |
| Allowlist/denylist no host (Claude Code `permissions.allow/deny`, `--allowedTools`) | ✅ | Aplicado pelo harness, não pelo modelo |
| `tools:` no frontmatter de subagente | ✅ | Subagente herda só o que listar (omitir = herda tudo → cuidado) |
| Credencial do servidor da tool (role DB read-only, scope OAuth) | ✅✅ | **Defesa final**: mesmo se tool for chamada errado, o backend nega |
| Hook `PreToolUse` | ✅ | Validação determinística de argumentos |

> Regra de ouro: **restrição vive o mais perto possível do recurso** (credencial/scope), com camadas acima como defesa em profundidade.

### Padrões de acesso eficiente em contexto

- **Paginação + filtros** com defaults pequenos (`limit=20`), campos `fields=[...]` selecionáveis.
- **Resposta concisa vs. detalhada** (`response_format: "concise" | "detailed"`) — padrão recomendado pela Anthropic em *Writing tools for agents*.
- **IDs opacos primeiro, detalhe sob demanda** (`list_*` → `get_*`).
- **Tools consolidadas por tarefa** (ex.: `schedule_event` em vez de `list_users` + `list_events` + `create_event`) — menos chamadas, menos tokens intermediários.
- **Execução de código com MCP** ([code execution with MCP](https://www.anthropic.com/engineering/code-execution-with-mcp)): em vez de carregar centenas de definições, o agente descobre/importa só as APIs necessárias e processa dados **fora** do contexto, devolvendo só o resumo.
- **Progressive discovery** de tools (ver [3.7](./37-descoberta-progressiva.md)).

### Subagentes: privilégio por papel

```yaml
# .claude/agents/pr-reviewer.md
---
name: pr-reviewer
description: Revisa diffs de PR. Somente leitura.
tools: Read, Grep, Glob        # allowlist explícita
model: sonnet
---
```

Orquestrador amplo + workers estreitos: cada worker recebe **só** as tools do seu papel; o orquestrador detém as de maior risco (e o gate humano).

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| "Instruir no prompt a não usar a tool X" | Não é enforcement; vulnerável a injection/erro |
| Dar todas as tools "por via das dúvidas" | Aumenta blast radius **e** degrada seleção |
| Restringir só na tool mas manter credencial admin | Bypass via outra rota/tool |
| Remover uma tool **necessária** | Quebra o fluxo; a resposta certa pode ser *restringir/substituir*, não remover |
| Subagente sem campo `tools` | Herda todas as tools do pai |
| Trocar tool por versão com mais parâmetros livres | Superfície maior, não menor |
| Confundir "menos tools" com "tools mais genéricas" | Genérica (`bash`) = mais privilégio |

**Heurística de escolha:** se a capacidade é necessária → restringir/substituir; se é desnecessária → remover; se o problema é **tamanho de saída** → substituir por acesso paginado/filtrado, não "aumentar contexto".

## Exemplo corporativo

**Banco digital — agente de atendimento (6 tools):** `search_kb`, `get_customer`, `run_sql`, `send_email`, `issue_refund`, `bash`.

| Tool | Decisão | Justificativa |
|------|---------|---------------|
| `bash` | **Remover** | Sem necessidade; privilégio máximo |
| `run_sql` | **Substituir** por `get_customer_summary(id, fields)` e `list_transactions(id, since, limit)` | Elimina SQL livre; saída controlada |
| `send_email` | **Restringir** | Só ao e-mail cadastrado; template fixo; validado em hook |
| `issue_refund` | **Restringir** | Teto por chamada, idempotency key obrigatória ([3.8](./38-confiabilidade-producao.md)), gate humano acima de R$ 500 |
| `get_customer` | **Restringir** | Mascarar PII (CPF parcial); scope read-only |
| `search_kb` | Manter | Paginado, `top_k` ≤ 10 |

Implementação do allowlist em MCP: [`exemplos/mcp-least-privilege-server.md`](../exemplos/mcp-least-privilege-server.md).

## Checklist

- [ ] Explico as três alavancas (remover/restringir/substituir) com um exemplo cada
- [ ] Sei por que prompt não é controle enforceable
- [ ] Identifico tool bloated por: saída enorme, parâmetros livres, modos múltiplos, sobreposição
- [ ] Defino allowlist por subagente (`tools:`) e credencial mínima no backend
- [ ] Desenho least-privilege para um agente com 6 tools

## Ver também

- [3.2 AuthN/AuthZ](./32-authn-authz.md) · [3.6 Mecanismo de conexão](./36-mecanismo-conexao.md) · [3.7 Descoberta progressiva](./37-descoberta-progressiva.md)
- [ESTUDO.md](./ESTUDO.md)
- Exemplo: [mcp-least-privilege-server.md](../exemplos/mcp-least-privilege-server.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
