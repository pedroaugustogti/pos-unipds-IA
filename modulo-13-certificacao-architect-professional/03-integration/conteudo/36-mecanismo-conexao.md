# 3.6 — Mecanismo de conexão: MCP × API/CLI direta × agent-to-agent

> **CCAR-P · D3 Integration (21%) · Skill 3.6**
> Fontes: Exam Guide v1.1 · [MCP — Introdução](https://modelcontextprotocol.io/introduction) · [MCP — Arquitetura](https://modelcontextprotocol.io/specification/2025-06-18/architecture) · [MCP — Transports](https://modelcontextprotocol.io/specification/2025-06-18/basic/transports) · [MCP — Authorization](https://modelcontextprotocol.io/specification/2025-06-18/basic/authorization) · [Anthropic — Tool use](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/overview) · [Anthropic — MCP connector](https://docs.anthropic.com/en/docs/agents-and-tools/mcp-connector) · [Code execution with MCP](https://www.anthropic.com/engineering/code-execution-with-mcp) · [Multi-agent research system](https://www.anthropic.com/engineering/multi-agent-research-system)

## Objetivo

Avaliar **MCP**, **API/CLI direta** e **handoff agent-to-agent (A2A/subagentes)** sob três eixos: **latência**, **segurança** e **estado**; escolher o mecanismo que atende a restrição dura do cenário.

## Conceitos

### Os três mecanismos

| Mecanismo | O que é | Quando brilha |
|-----------|---------|---------------|
| **MCP** (Model Context Protocol) | Protocolo aberto cliente↔servidor: **tools**, **resources**, **prompts** (+ roots, sampling, elicitation). Host (Claude Code/Desktop/app) ↔ MCP client ↔ MCP server | Integração **reutilizável** entre vários clientes/agentes; ecossistema; descoberta dinâmica de capacidades; governança central (auth, allowlist, auditoria) |
| **API/CLI direta** (tool use custom, `gh`, `aws`, `kubectl`, `psql`) | Função/tool escrita sob medida, ou agente executando CLI via bash | **Uma** integração, em **um** app; CLI já conhecido pelo modelo (git/gh/docker); menor overhead; controle fino |
| **Agent-to-agent / subagente** | Delegação a outro agente com **contexto próprio** (subagente, handoff, A2A) | Tarefa **autônoma, multi-passo**, que polui contexto; paralelismo; especialização; isolamento de contexto/privilégio |

### Matriz de decisão

| Critério | MCP | API/CLI direta | Agent-to-agent |
|----------|-----|----------------|----------------|
| **Latência** | + hop (cliente↔servidor); stdio local ≈ baixo; HTTP remoto ↑ | Menor (sem camada) | Maior (novo loop de agente, múltiplos turns) |
| **Reuso entre clientes** | ★★★ | ★ (integração por app) | ★★ |
| **Segurança/governança** | Central: OAuth 2.1, allowlist, audit — mas **novo servidor = nova superfície/supply chain** | Você controla tudo; sem padrão | Isolamento de privilégio por agente; mais um ator a auditar |
| **Estado** | Servidor pode manter sessão/conexão (DB, browser); protocolo stateful (sessões) | Stateless por chamada (você gerencia) | Estado **no agente delegado** (contexto próprio); retorno = resumo |
| **Tokens de contexto** | Definições de tools consomem contexto (mitigar com tool search / code exec) | Só as tools que você declarar; CLI familiar = poucos tokens de instrução | Resultado volta compacto; subagente absorve o ruído |
| **Esforço** | Médio (servidor) / baixo (usar existente) | Baixo p/ 1 uso | Médio-alto (orquestração, contratos de handoff) |
| **Manutenção/versão** | Servidor evolui independente | Acoplado ao app | Acoplado ao contrato entre agentes |

### Regras práticas

- **Usar MCP quando:** vários clientes/agentes precisam do mesmo sistema; existe servidor oficial/mantido; precisa de governança/auth padrão; quer *resources* e *prompts*, não só tools.
- **Usar API/CLI direta quando:** integração única/simples; CLI **bem conhecido** pelo modelo (git, gh, docker, kubectl); latência crítica; segurança exige zero componentes de terceiros; sandbox local.
- **Usar subagente/A2A quando:** a tarefa é **grande e exploratória** (pesquisa, varredura de código), gera muito output intermediário, é **paralelizável**, ou exige **privilégios distintos**; a resposta ao orquestrador é um **resumo**.
- **Combinar:** orquestrador → subagentes → cada um com MCP/CLI/API necessários.

### Transportes MCP

| Transporte | Uso | Auth |
|------------|-----|------|
| **stdio** | Servidor **local**, processo filho do cliente; baixa latência | Credenciais do ambiente |
| **Streamable HTTP** | Servidor **remoto**, multi-cliente, SaaS | OAuth 2.1 + PKCE, audience-bound tokens |
| SSE (legado) | Substituído por Streamable HTTP | — |

### Estado

- **Stateless** (chamada independente) → escala horizontal, retry simples (com idempotência, [3.8](./38-confiabilidade-producao.md)).
- **Stateful** (sessão de browser, transação aberta, conexão DB) → MCP com sessão ou subagente dedicado; cuidado com failover.
- **Estado do agente** (contexto) ≠ **estado do sistema** (dados): handoff entre agentes deve passar **o mínimo necessário** (objetivo, restrições, IDs, artefatos), não o transcript inteiro.

### Handoff: contrato mínimo

```json
{
  "task": "Reconciliar fatura INV-9923",
  "constraints": ["somente leitura em ERP", "máx 15 min"],
  "inputs": { "invoice_id": "INV-9923", "tenant": "acme" },
  "expected_output": { "schema": "ReconciliationReport v2" }
}
```

Sem contrato → ambiguidade, perda de contexto, retrabalho.

### Segurança comparada

- **MCP de terceiros** = código executando com seus privilégios → revisar origem, pinar versão, sandbox, allowlist de tools; descrições de tool podem conter **tool poisoning/prompt injection**.
- **CLI via bash** = privilégio amplo → sandbox, allowlist de comandos (permissões do Claude Code), sem credenciais admin.
- **Subagente** = bom para **segregar** privilégio (subagente leitor vs escritor).

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| "MCP sempre" | Integração única/CLI conhecido: overhead sem ganho |
| "CLI sempre" | Sem reuso, sem governança/auth padrão para vários clientes |
| Subagente para chamada simples | Latência e custo de um loop completo desnecessário |
| Enviar o transcript inteiro no handoff | Polui contexto e vaza dados; passar contrato mínimo |
| Servidor MCP de terceiros sem revisão | Supply chain/poisoning |
| Usar stdio para serviço compartilhado remoto | Não escala/multi-cliente; usar HTTP |
| Ignorar tokens de definição de tools MCP | Dezenas de servidores = contexto inflado (ver 3.7) |
| Token passthrough em MCP | Proibido (ver 3.2) |

## Exemplo corporativo

**Fintech — três necessidades:**

| Necessidade                                                      | Escolha                                        | Justificativa                                             |
| ---------------------------------------------------------------- | ---------------------------------------------- | --------------------------------------------------------- |
| Agentes de suporte, engenharia e dados consultam o mesmo **CRM** | **MCP** (HTTP, OAuth)                          | Reuso multi-cliente + auth/auditoria central              |
| Agente de CI abre PR e comenta no GitHub                         | **CLI** `gh`**/API direta**                    | Modelo já conhece; única integração; baixa latência       |
| Auditoria de 300 repositórios por vulnerabilidade                | **Subagentes** paralelos (1 por repo) + resumo | Ruído volumoso isolado; paralelismo; privilégio read-only |

## Checklist

- [x] Comparo MCP × API/CLI × A2A em latência, segurança e estado
- [x] Sei quando CLI direto vence MCP
- [x] Defino contrato mínimo de handoff
- [x] Escolho transporte MCP (stdio × HTTP) corretamente
- [x] Reconheço riscos de MCP de terceiros

## Ver também

- [3.1 Least-privilege](./31-least-privilege-tools.md) · [3.2 AuthN/AuthZ](./32-authn-authz.md) · [3.7 Descoberta progressiva](./37-descoberta-progressiva.md)
- Foundations (loops, tools, Claude Code): [modulo-12](../../../modulo-12-certificacao-architect-foundations/)
- [ESTUDO.md](./ESTUDO.md)
- Exemplo: [connection-mechanism-decision.md](../exemplos/connection-mechanism-decision.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
