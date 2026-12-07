# 3.5 — Arquitetura de retrieval

> **CCAR-P · D3 Integration (21%) · Skill 3.5**
> Fontes: Exam Guide v1.1 · [Anthropic — Contextual Retrieval](https://www.anthropic.com/news/contextual-retrieval) · [Anthropic — Embeddings](https://docs.anthropic.com/en/docs/build-with-claude/embeddings) · [Prompt caching](https://docs.anthropic.com/en/docs/build-with-claude/prompt-caching) · [Search results content blocks / Citations](https://docs.anthropic.com/en/docs/build-with-claude/citations) · [Claude Code — como o agente busca (grep/glob em vez de índice)](https://www.anthropic.com/engineering/claude-code-best-practices) · [MCP — Resources](https://modelcontextprotocol.io/specification/2025-06-18/server/resources)

## Objetivo

Escolher entre **(a) corpus completo em contexto**, **(b) pipeline RAG pré-construído** e **(c) busca agentic com tools**; saber **quando indexar**, **como fazer chunking** pelo formato do documento, escolher **dense / sparse / hybrid**, aplicar **contextual retrieval**, **filtros de metadata** e **fallbacks**.

## Conceitos

### 1. As três arquiteturas

| Arquitetura | Como funciona | Melhor quando | Limites |
|-------------|---------------|---------------|---------|
| **Corpus completo em contexto** | Todo o material no prompt (+ prompt caching) | Corpus **pequeno** (< ~200k tokens / ~500 páginas), estável, consultado muito → cache | Custo/latência por chamada; limite de janela; "lost in the middle" |
| **RAG pré-construído** | Ingestão → chunk → embed/index → retrieve top-k → gerar | Corpus **grande**, **estável**, prosa/documentos, perguntas de lookup, baixa latência e custo previsível | Pipeline para manter; chunk pode perder contexto; índice fica **stale**; ruim p/ multi-hop e dados estruturados |
| **Busca agentic (tools)** | Agente itera: `search` → lê → refina → `grep`/`open`/`query` | Corpus **mudando**, **estruturado**, código, multi-hop, queries exploratórias, "estado vivo" | Mais turns → mais latência/tokens; depende da qualidade das tools |

**Árvore de decisão:**

```
Corpus cabe no contexto (e é estável)?  ──sim──▶ Full context + prompt caching
  │não
Dados estruturados / estado vivo (preço, estoque, saldo, ticket)? ──sim──▶ TOOLS/SQL/API (nunca embeddings)
  │não
Corpus grande, estável, documentos em prosa, lookup rápido? ──sim──▶ RAG (hybrid + contextual + rerank)
  │não
Muda constantemente / exploratório / multi-hop / código? ──sim──▶ Busca agentic (grep/glob/search tools)
  │
Misto ──▶ HÍBRIDO: RAG para prosa + tools para estruturado/live + fallback agentic
```

### 2. Regra de ouro: **NUNCA embute linhas estruturadas**

| Dado | Errado | Certo |
|------|--------|-------|
| Linhas de tabela (pedidos, saldos, preços, SKUs) | Embeddar cada row | Tool que consulta SQL/API (`get_order(id)`, `query_orders(filters)`) |
| Valores numéricos exatos, datas, IDs | Similaridade vetorial | Match exato / filtro / agregação |
| Estado vivo (estoque, status de incidente) | Índice (stale em minutos) | Tool em tempo real |

Embeddings capturam **semântica aproximada**, não igualdade exata, agregação nem frescor. "Quantos pedidos em aberto do cliente X?" é query, não busca semântica.

### 3. Chunking por formato do documento

| Formato | Estratégia | Observações |
|---------|------------|-------------|
| Docs técnicos / markdown | Por **headings/seções**, preservando hierarquia (breadcrumb no chunk) | Evitar quebrar code blocks/tabelas |
| Contratos / jurídico | Por **cláusula/artigo**, incluir número e título | Overlap pequeno; metadata `contrato_id`, `vigência` |
| FAQ / KB | **1 Q&A = 1 chunk** | Embeda a pergunta |
| Tickets / e-mails / chats | Por **mensagem/thread**, metadata autor/data | Thread resumida como contexto |
| PDFs com tabelas/figuras | Extração layout-aware; tabela como unidade + legenda | Tabelas gigantes → tool estruturada |
| Código | Por **função/classe/símbolo** (AST), não por N linhas | Ou busca agentic com grep/LSP |
| Transcrições longas | Por **tópico/janela de tempo** com overlap | Metadata `speaker`, `timestamp` |
| Texto corrido | Tamanho fixo (~200–800 tokens) + overlap 10–20% | Baseline simples |

Princípio: **chunk = unidade semântica auto-contida** que responderia a uma pergunta; pequeno demais perde contexto, grande demais dilui o embedding.

### 4. Dense × Sparse × Hybrid

| Método | Força | Fraqueza |
|--------|-------|----------|
| **Dense** (embeddings) | Sinonímia, paráfrase, intenção | Falha em termos raros, códigos, IDs, siglas, nomes exatos |
| **Sparse** (BM25/TF-IDF) | Match **lexical exato** (SKU, erro `E-4012`, nome de função) | Sem semântica/sinônimos |
| **Hybrid** | Combina via **rank fusion** (RRF) ou pesos | Dois índices para manter |
| **+ Rerank** | Cross-encoder reordena top 50–150 → top 5–20 | + latência/custo moderado |

Recomendação padrão da Anthropic (Contextual Retrieval): **embeddings + BM25 + rank fusion + rerank**.

### 5. Contextual Retrieval (Anthropic)

Problema: chunk isolado perde contexto ("A receita cresceu 3% vs trimestre anterior" — de qual empresa/período?).

Solução: antes de indexar, **prefixar cada chunk com um contexto curto (50–100 tokens) gerado por Claude** a partir do documento inteiro; aplicar tanto no **embedding** (Contextual Embeddings) quanto no **BM25** (Contextual BM25).

Resultados reportados pela Anthropic (benchmark deles): contextual embeddings + contextual BM25 reduzem falhas de retrieval top-20 em ~**49%**; com reranking, ~**67%**.

Custo viável com **prompt caching**: o documento completo é cacheado e reusado para gerar o contexto de cada chunk (ingestão única, custo por milhão de tokens de documento baixo).

Exemplo de prompt de contextualização e código: [`exemplos/rag-contextual-retrieval.md`](../exemplos/rag-contextual-retrieval.md).

### 6. Metadata filters

Pré-filtrar **antes** da similaridade reduz ruído e custo e aplica **autorização**:

- `tenant_id`, `acl_group` → **segurança** (nunca confie só no prompt para isolar tenants).
- `doc_type`, `produto`, `idioma`, `versão`, `vigente=true`, `data >=`.
- Filtro vem de entidades extraídas da query (ou tool args), não do embedding.

### 7. Fallbacks

| Falha | Fallback |
|-------|----------|
| top-k com baixa pontuação / nenhum resultado | Reformular query (query rewriting/HyDE), ampliar top-k, remover filtros brandos |
| Busca semântica miss em termo exato | Sparse/BM25 ou `grep` |
| Índice stale / documento recém-publicado | Busca agentic direta na fonte; tool live |
| Resposta requer dado estruturado | Tool SQL/API |
| Nada encontrado | **Dizer que não sabe** / escalar a humano — não inventar; citar fontes (Citations) |
| Vector DB indisponível | Degradar para BM25 local / cache / mensagem controlada |

### 8. Quando **indexar** (e quando não)

Indexe quando: corpus grande, estável, muitas consultas, SLA de latência apertado, documentos em prosa.
Não indexe quando: corpus pequeno (use cache), dado muda a cada minuto, dado é estruturado, volume de consulta baixo (custo de pipeline > benefício), exploração de código (grep/glob).

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| Embeddar tabelas/linhas estruturadas | Perde exatidão/agregação/frescor — usar tool |
| RAG para "estado vivo" | Índice stale; usar API em tempo real |
| Só dense para códigos/IDs/SKUs | Falha lexical → adicionar BM25 |
| Chunk de tamanho fixo em contrato/código | Quebra unidade semântica |
| Aumentar `top_k` para "resolver" tudo | Ruído, tokens, latência; preferir rerank + contextual |
| Full context para 5 GB de docs | Impossível/caro; indexar |
| RAG para corpus de 30 páginas estável | Over-engineering; full context + cache |
| Isolamento de tenant só por prompt | Usar metadata filter/ACL no índice |
| Sem fallback "não encontrei" | Alucinação |
| Contextual Retrieval sem caching | Custo de ingestão alto |

## Exemplo corporativo

**Operadora de saúde — assistente para corretores:**

| Fonte | Natureza | Solução |
|-------|----------|---------|
| Manual de produtos e regulamentos (PDFs, 40 mil páginas) | Prosa estável | RAG: chunk por seção, contextual retrieval, hybrid + rerank, filtro `produto`, `vigente` |
| Tabela de preços/coberturas por plano | Estruturado, muda mensal | Tool `get_price(plano, faixa_etaria)` (SQL) |
| Status da proposta do cliente | Estado vivo | Tool/API `get_proposal_status(id)` |
| Códigos de procedimento (TUSS) | IDs exatos | BM25/lookup exato (+ tool) |
| Circulares recém-publicadas (hoje) | Fora do índice | Fallback: busca agentic na fonte |

Orquestração: o agente decide por tool entre `search_manuals` (RAG), `get_price`, `get_proposal_status`; se retrieval score < limiar → reformula 1× → fallback → "não encontrei, encaminhando ao suporte".

## Checklist

- [ ] Aplico a árvore de decisão (full context × RAG × agentic × tools)
- [ ] Recito a regra "nunca embedar linhas estruturadas; estado vivo via tools"
- [ ] Escolho chunking por tipo de documento
- [ ] Justifico dense × sparse × hybrid + rerank
- [ ] Explico contextual retrieval (o que, por quê, custo via caching)
- [ ] Uso metadata filters para relevância **e** autorização
- [ ] Defino ≥ 3 fallbacks

## Ver também

- [3.3 Restrição de desempenho](./33-restricao-desempenho.md) · [3.7 Descoberta progressiva](./37-descoberta-progressiva.md)
- [ESTUDO.md](./ESTUDO.md)
- Exemplos: [rag-contextual-retrieval.md](../exemplos/rag-contextual-retrieval.md) · [retrieval-decision-matrix.md](../exemplos/retrieval-decision-matrix.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
