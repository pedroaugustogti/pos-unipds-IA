# RAG com índice híbrido + Contextual Retrieval

> Skill **3.5** · Fontes: [Anthropic — Introducing Contextual Retrieval](https://www.anthropic.com/news/contextual-retrieval) · [Prompt caching](https://docs.anthropic.com/en/docs/build-with-claude/prompt-caching) · [Citations](https://docs.anthropic.com/en/docs/build-with-claude/citations)

## Cenário corporativo

Operadora de saúde: 40 mil páginas de manuais e regulamentos (PDF), estáveis, atualizadas trimestralmente. Corretores perguntam "carência para cirurgia bariátrica no Plano Prata 2026?". Falha atual: chunks tipo "A carência é de 24 meses" sem indicar plano/procedimento → retrieval traz o chunk errado. Preços e status de proposta ficam **fora** do índice (tools).

## Pipeline

```
PDF ─▶ parse (layout-aware) ─▶ chunk por seção ─▶ [Claude: contexto 50-100 tok por chunk, doc em cache]
     ─▶ chunk contextualizado ─▶ ┬─ embeddings (dense) ─▶ vector index
                                 └─ BM25 (sparse)      ─▶ lexical index
Query ─▶ filtros metadata ─▶ dense top-150 + BM25 top-150 ─▶ RRF ─▶ rerank ─▶ top-10 ─▶ Claude + Citations
        └─ fallback se score < limiar
```

## 1. Prompt de contextualização

```text
<document>
{{WHOLE_DOCUMENT}}
</document>
Here is the chunk we want to situate within the whole document
<chunk>
{{CHUNK_CONTENT}}
</chunk>
Please give a short succinct context to situate this chunk within the overall document
for the purposes of improving search retrieval of the chunk. Answer only with the succinct context and nothing else.
```

O documento inteiro fica no bloco com `cache_control` → reuso entre todos os chunks do mesmo documento (ingestão barata).

## 2. Ingestão (TypeScript)

```ts
import Anthropic from "@anthropic-ai/sdk";
const client = new Anthropic();

interface Chunk { id: string; docId: string; text: string; meta: Record<string, string | boolean> }

async function contextualize(doc: string, chunk: Chunk): Promise<string> {
  const res = await client.messages.create({
    model: "claude-haiku-4-5",           // modelo pequeno basta; ajuste ao modelo disponível
    max_tokens: 150,
    messages: [{
      role: "user",
      content: [
        { type: "text", text: `<document>\n${doc}\n</document>`, cache_control: { type: "ephemeral" } },
        { type: "text", text:
          `Here is the chunk we want to situate within the whole document\n<chunk>\n${chunk.text}\n</chunk>\n` +
          `Please give a short succinct context to situate this chunk within the overall document ` +
          `for the purposes of improving search retrieval of the chunk. Answer only with the succinct context and nothing else.` },
      ],
    }],
  });
  const ctx = res.content[0].type === "text" ? res.content[0].text.trim() : "";
  return `${ctx}\n\n${chunk.text}`;     // texto indexado = contexto + chunk
}

export async function ingest(doc: string, chunks: Chunk[]) {
  for (const c of chunks) {
    const contextual = await contextualize(doc, c);
    await vectorIndex.upsert({ id: c.id, vector: await embed(contextual), metadata: c.meta, text: contextual });
    await bm25Index.add({ id: c.id, text: contextual, metadata: c.meta });   // BM25 também contextual
  }
}
```

## 3. Chunking por estrutura (seção/cláusula)

```ts
// Por heading; preserva breadcrumb; evita quebrar tabelas
function chunkBySection(md: string, docId: string, meta: Record<string, string | boolean>): Chunk[] {
  const parts = md.split(/\n(?=#{1,3}\s)/);
  return parts.map((p, i) => {
    const heading = p.match(/^#{1,3}\s+(.+)/)?.[1] ?? "intro";
    return { id: `${docId}#${i}`, docId, text: p, meta: { ...meta, section: heading } };
  });
}
```

## 4. Consulta híbrida + filtros + fallback

```ts
const RRF_K = 60;
function rrf(lists: string[][]): string[] {
  const score = new Map<string, number>();
  for (const list of lists)
    list.forEach((id, rank) => score.set(id, (score.get(id) ?? 0) + 1 / (RRF_K + rank + 1)));
  return [...score].sort((a, b) => b[1] - a[1]).map(([id]) => id);
}

export async function retrieve(q: string, filters: { produto?: string; vigente?: boolean; tenant: string }) {
  const where = { ...filters };                                  // tenant/ACL sempre no filtro
  const [dense, sparse] = await Promise.all([
    vectorIndex.search(await embed(q), { topK: 150, where }),
    bm25Index.search(q, { topK: 150, where }),
  ]);
  const fused = rrf([dense.map(r => r.id), sparse.map(r => r.id)]).slice(0, 150);
  const ranked = await rerank(q, await loadTexts(fused));       // cross-encoder
  const top = ranked.slice(0, 10);

  if (top.length === 0 || top[0].score < 0.35) {
    // Fallback escalonado
    const rewritten = await rewriteQuery(q);                     // 1 reformulação
    const retry = await hybridOnce(rewritten, { ...where, vigente: undefined });
    if (retry[0]?.score >= 0.35) return retry;
    return { notFound: true };                                   // "não encontrei" → humano/ busca agentic
  }
  return top;
}
```

## 5. Geração com citações e fonte única da verdade para dados vivos

```ts
const tools = [
  { name: "search_manuals", description: "Busca semântica+lexical em manuais/regulamentos (prosa estável).", input_schema: {/*...*/} },
  { name: "get_price", description: "Preço/cobertura exatos por plano e faixa etária (SQL). Use para valores — nunca infira de texto.", input_schema: {/*...*/} },
  { name: "get_proposal_status", description: "Status em tempo real de uma proposta.", input_schema: {/*...*/} },
];
```

Linhas de tabela de preços **não** são embeddadas: valor exato/agregação → tool.

## Resultados esperados (referência Anthropic, benchmark próprio)

| Configuração | Redução de falhas top-20 vs. embeddings simples |
|--------------|:-----------------------------------------------:|
| Contextual Embeddings | ~35% |
| + Contextual BM25 | ~49% |
| + Reranking | ~67% |

Valide em **seu** golden set (recall@k, MRR) antes de adotar — ver D4.

## Armadilhas

- Contextualizar só embeddings e esquecer BM25.
- Gerar contexto sem prompt caching (custo de ingestão alto).
- Isolamento de tenant só por prompt — use `where`.
- Embeddar a tabela de preços.
- Sem fallback → alucinação.

## Ver também

- [3.5](../conteudo/35-arquitetura-retrieval.md) · [retrieval-decision-matrix.md](./retrieval-decision-matrix.md)
