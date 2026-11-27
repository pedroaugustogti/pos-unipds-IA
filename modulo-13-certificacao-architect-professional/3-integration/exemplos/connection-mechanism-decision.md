# Decisão de mecanismo de conexão: MCP × API/CLI × agent-to-agent

> Skill **3.6** · Fontes: [MCP — Arquitetura](https://modelcontextprotocol.io/specification/2025-06-18/architecture) · [MCP — Transports](https://modelcontextprotocol.io/specification/2025-06-18/basic/transports) · [Claude Code — Subagents](https://docs.anthropic.com/en/docs/claude-code/sub-agents) · [Multi-agent research system](https://www.anthropic.com/engineering/multi-agent-research-system)

## Casos corporativos

| # | Cenário | Restrição dominante | Escolha | Justificativa |
|---|---------|---------------------|---------|---------------|
| 1 | Suporte, engenharia e dados consultam o **mesmo CRM** | Reuso + governança | **MCP remoto (Streamable HTTP + OAuth 2.1)** | Um servidor, vários clientes; auth/auditoria centralizadas |
| 2 | Agente de CI abre PR/comenta no GitHub | Latência, simplicidade | **CLI `gh` / API direta** | Modelo conhece `gh`; integração única; sem camada extra |
| 3 | Dev local consulta DB de staging | Segurança local, baixa latência | **MCP stdio** (read-only) ou `psql` com role RO | Processo local; credencial do ambiente |
| 4 | Varredura de vulnerabilidades em 300 repos | Volume de ruído, paralelismo | **Subagentes** (1/repo) → resumos | Contexto isolado; paralelismo; privilégio read-only |
| 5 | Pesquisa profunda multi-fonte | Amplitude | **Orquestrador + subagentes** | Subagentes absorvem resultados brutos; retornam síntese |
| 6 | Sessão de browser autenticada com estado | Estado | **MCP com sessão** ou subagente dedicado | Estado (cookies/aba) vive no servidor/agente |
| 7 | Sistema legado sem API, só batch SFTP | Compatibilidade | **Tool custom** + job assíncrono | MCP não agrega valor |
| 8 | Requisito: nenhum código de terceiros em produção | Segurança dura | **API direta + tool própria** (ou MCP **próprio**) | Elimina supply chain externa |
| 9 | 12 servidores MCP inflam contexto | Contexto | MCP + **tool search / code execution** | Ver 3.7 |
| 10 | Handoff triagem → especialista de cobrança | Especialização/privilégio | **A2A/subagente** com contrato mínimo | Privilégio de escrita só no especialista |

## Fluxo

```mermaid
flowchart TD
  S[Preciso conectar capacidade X] --> Q1{Vários clientes/agentes vão usar?}
  Q1 -- sim --> MCP[MCP: servidor reutilizável, auth central]
  Q1 -- não --> Q2{CLI/API simples e bem conhecida pelo modelo?}
  Q2 -- sim --> DIR[API/CLI direta]
  Q2 -- não --> Q3{Tarefa longa, autônoma, ruidosa ou paralelizável?}
  Q3 -- sim --> A2A[Subagente / handoff]
  Q3 -- não --> TOOL[Tool custom simples]
```

## Contrato de handoff (A2A) — tipado

```ts
interface Handoff<TInput, TOutput> {
  task: string;                  // objetivo em 1 frase
  constraints: string[];         // limites: read-only, tempo, escopo
  input: TInput;                 // IDs/artefatos, NÃO o transcript inteiro
  outputSchema: object;          // JSON Schema do retorno esperado
  traceId: string;               // correlação (3.4)
  idempotencyKey?: string;       // se o especialista tiver side effects (3.8)
}
```

## Comparativo de latência (ordem de grandeza)

| Mecanismo | Overhead típico por chamada |
|-----------|-----------------------------|
| CLI/API direta | Chamada da tool |
| MCP stdio | + IPC local (desprezível) |
| MCP HTTP | + RTT de rede + auth |
| Subagente | + loop completo do agente (múltiplos turns) |

## Segurança por mecanismo

| Mecanismo | Risco principal | Mitigação |
|-----------|-----------------|-----------|
| MCP terceiros | Supply chain, tool poisoning, token passthrough | Revisão/pin de versão, allowlist, sandbox, token audience-bound |
| CLI via bash | Privilégio amplo, injection | Permissões allow/deny, sandbox, credencial mínima |
| Subagente | Herda tools/permissões | `tools:` explícito; privilégio por papel |

## Ver também

- [3.6](../conteudo/36-mecanismo-conexao.md) · [mcp-least-privilege-server.md](./mcp-least-privilege-server.md)
