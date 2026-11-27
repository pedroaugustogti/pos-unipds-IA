# Matriz de decisão de retrieval (casos corporativos)

> Skill **3.5** · Fontes: [Contextual Retrieval](https://www.anthropic.com/news/contextual-retrieval) · [Claude Code best practices](https://www.anthropic.com/engineering/claude-code-best-practices) · [MCP — Resources](https://modelcontextprotocol.io/specification/2025-06-18/server/resources)

## Fluxo

```mermaid
flowchart TD
  A[Dados da pergunta] --> B{Estruturado ou estado vivo?}
  B -- sim --> T[Tools: SQL / API — nunca embeddings]
  B -- não --> C{Corpus cabe em contexto e é estável?}
  C -- sim --> F[Full context + prompt caching]
  C -- não --> D{Prosa estável e grande, lookup rápido?}
  D -- sim --> R[RAG: chunk por forma + hybrid + contextual + rerank + filtros]
  D -- não --> E{Muda sempre / código / multi-hop?}
  E -- sim --> G[Busca agentic: grep/glob/search/open]
  E -- não --> H[Híbrido + fallback agentic]
```

## Casos

| # | Caso | Natureza | Decisão | Por quê | Fallback |
|---|------|----------|---------|---------|----------|
| 1 | Política interna de 60 páginas (RH), estável, ~80 consultas/dia | Pequeno, estável | **Full context + cache** | Cabe (~40k tokens); sem pipeline | — |
| 2 | 40k páginas de manuais de produto | Grande, prosa, estável | **RAG** hybrid + contextual + rerank | Escala e latência baixa | Busca agentic na fonte |
| 3 | Saldo, limite e últimas transações | Estruturado/live | **Tool** (API) | Exato, fresco, autorizado | Mensagem controlada |
| 4 | Catálogo de 2M de SKUs (preço, estoque) | Linhas estruturadas | **Tool SQL/API** + busca por SKU exata | Nunca embeddar rows | — |
| 5 | Descrição de produto em linguagem natural ("tênis impermeável leve") | Prosa curta | **Dense (+ filtros de metadata)**, resolve SKU → tool de preço | Semântica + filtro | BM25 |
| 6 | Base de código de 500k linhas | Código, muda por commit | **Busca agentic** (grep/glob/LSP) | Índice fica stale; símbolos exatos | Chunk AST + índice |
| 7 | Logs de erro com códigos `E-4012` | Tokens exatos | **BM25/grep** + dense secundário | Falha lexical em dense | — |
| 8 | Contratos (cláusulas, vigência) | Estruturado por cláusula | RAG chunk por **cláusula** + filtros `contrato_id`/`vigência` | Preserva unidade jurídica | Leitura integral do contrato (full context do doc único) |
| 9 | Transcrições de reuniões (horas) | Texto longo temporal | Chunk por tópico/tempo + metadata `speaker/data` | Granularidade | Sumarização hierárquica |
| 10 | Pergunta multi-hop ("quais clientes do plano X abriram chamado após reajuste?") | Cruza fontes | **Agentic** (SQL + KB + CRM) | Decomposição e joins | Humano |
| 11 | Multi-tenant SaaS KB | Prosa + isolamento | RAG com `tenant_id` no **filtro do índice** | AuthZ no recurso | — |
| 12 | Notícias de hoje | Fora do índice | Busca agentic/web | Frescor | Mensagem "sem informação" |

## Roteador (pseudo)

```ts
type Route = "tools" | "full_context" | "rag" | "agentic";

function route(q: Query, corpus: CorpusInfo): Route {
  if (q.needsExactOrAggregate || q.needsLiveState) return "tools";
  if (corpus.tokens < 150_000 && corpus.stable) return "full_context";   // + cache_control
  if (corpus.stable && corpus.kind === "prose") return "rag";
  return "agentic";
}
```

## Descritores de tool que ajudam o modelo a escolher

```text
search_manuals: Busca em manuais/regulamentos (texto). NÃO use para preços/valores.
get_price:      Preço exato (SQL). Use para qualquer valor monetário.
get_proposal_status: Estado atual (tempo real). Use para status de propostas.
```

## Armadilhas

- Resolver tudo com RAG.
- Embeddar tabela "porque já está pronto".
- Full context em corpus enorme sem cache.
- Ignorar `tenant_id` no índice.

## Ver também

- [3.5](../conteudo/35-arquitetura-retrieval.md) · [rag-contextual-retrieval.md](./rag-contextual-retrieval.md)
