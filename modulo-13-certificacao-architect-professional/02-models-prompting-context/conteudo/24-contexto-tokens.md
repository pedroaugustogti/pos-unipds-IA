# 2.4 — Composição de contexto e economia de tokens

> **CCAR-P · D2 Models/Prompting/Context · 2.4**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Context windows](https://docs.anthropic.com/en/docs/build-with-claude/context-windows) · [Prompt caching](https://docs.anthropic.com/en/docs/build-with-claude/prompt-caching) · [Token counting](https://docs.anthropic.com/en/docs/build-with-claude/token-counting)

## Objetivo

Analisar **composição do contexto** e **caching** sob **orçamento de tokens** e **volume de chamadas**, reduzindo consumo **sem perder informação relevante**.

## Conceitos-chave

### O que ocupa a janela

| Componente | Característica | Alavanca |
|------------|----------------|----------|
| System prompt | Estável, repetido em toda chamada | **Cache**; enxugar |
| Definições de tools | Estáveis; crescem com nº de tools | Cache; carregar só tools relevantes (progressive disclosure) |
| Exemplos few-shot | Estáveis | Cache; menos e mais diversos |
| Documentos/retrieval | Variável, grande | Retrieval seletivo, chunking, resumo |
| Histórico de conversa | Cresce a cada turno | Truncar/compactar/editar ([2.6](./26-reasoning-lifecycle.md)) |
| Resultados de tools | Podem ser enormes | Limitar/paginar/filtrar na origem |
| Mensagem do usuário | Dinâmica | — |
| Thinking/saída | Cobrados como saída | Controlar effort/budget; `max_tokens` |

### Economia de tokens: onde está o dinheiro

Custo por chamada ≈ `tokens_entrada_não_cacheados × p_in + tokens_cache_write × p_write + tokens_cache_read × p_read + tokens_saída × p_out`.

Heurísticas:

- **Saída custa mais** que entrada por token → thinking e verbosidade são caros.
- **Volume × prefixo estável** = candidato nº 1 a cache.
- **Resultados de tools verbosos** em loops agentic costumam dominar o histórico.

### Prompt caching (visão de custo)

| Aspecto | Resumo |
|---------|--------|
| Ativação | `cache_control: {"type": "ephemeral"}` em blocos |
| Leitura de cache | Fração do preço de entrada (ordem de ~10%) |
| Escrita de cache | Prêmio sobre entrada (TTL padrão 5 min com sobrecusto ~25%; opção de TTL maior com sobrecusto maior) |
| Mínimo | Prefixo mínimo de tokens para ser cacheável (varia por modelo) |
| Hit | Exige **prefixo idêntico** até o breakpoint |
| Ganho | Custo **e** latência (menos tokens processados) |

> Confirme valores atuais no pricing/docs; a prova testa o raciocínio de **quando compensa**: prefixo grande, estável, reutilizado dentro do TTL.

Break-even simplificado: com escrita 1,25× e leitura 0,1×, o cache compensa já a partir da **2ª chamada** dentro do TTL se o prefixo for reutilizado.

### Reduzir sem perder informação

| Técnica | Risco | Mitigação |
|---------|-------|-----------|
| Retrieval top-k | Perder trecho crítico | Eval de recall; reranking |
| Resumo de histórico | Perder detalhes | Preservar fatos-chave (IDs, decisões) em memória estruturada |
| Truncar resultado de tool | Cortar o dado necessário | Paginar; tool aceita filtros/campos |
| Remover tools não usadas | Falta de capacidade | Roteamento por intenção |
| Compactar few-shot | Perder cobertura | Medir em eval |

### Medir antes de otimizar

- Use `usage` da resposta: `input_tokens`, `output_tokens`, `cache_creation_input_tokens`, `cache_read_input_tokens`.
- **Token counting API** para estimar antes de enviar.
- Dashboards: tokens por componente, taxa de cache hit, custo por tarefa.

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| "Cortar o system prompt para economizar" quando ele é cacheável | Cachear; cortar só o redundante |
| Cache em conteúdo que muda a cada chamada | Sem hit; custo de escrita desperdiçado |
| Truncar contexto às cegas | Pode perder info relevante; priorizar relevância |
| Esquecer saída/thinking no orçamento | Saída é o token mais caro |
| Colocar timestamp/ID no início do prompt cacheado | Invalida prefixo |
| Otimizar tokens sem medir hit rate | Meça `cache_read_input_tokens` |
| Janela grande como substituta de retrieval | Custo e degradação (lost-in-the-middle) |

## Exemplo corporativo

**Help desk de TI (200 mil chamadas/dia).** Cada chamada envia: system (1,5k) + 24 tools (6k) + política de TI (30k) + KB retrieval (4k) + pergunta (0,3k).

| Antes | Depois |
|-------|--------|
| 41,8k tokens/chamada, todos "novos" | Prefixo estável 37,5k **cacheado**; dinâmico ~4,3k |
| Custo de entrada integral | ~Leitura de cache no prefixo (fração do custo) |
| p95 7,2 s | p95 ~3,5 s |

Ações: reordenar (estável → dinâmico), `cache_control` após a política, limitar KB a top-4 com rerank, carregar só tools da categoria. Ver [`../exemplos/caso-01-cache-layout.md`](../exemplos/caso-01-cache-layout.md).

## Snippet de código

Monitor de custo e hit rate (Python):

```python
def log_usage(resp):
    u = resp.usage
    cached = getattr(u, "cache_read_input_tokens", 0) or 0
    created = getattr(u, "cache_creation_input_tokens", 0) or 0
    total_in = u.input_tokens + cached + created
    hit_rate = cached / total_in if total_in else 0
    metrics.gauge("llm.cache_hit_rate", hit_rate)
    metrics.incr("llm.output_tokens", u.output_tokens)
```

Estimativa prévia (TypeScript):

```ts
const { input_tokens } = await client.messages.countTokens({
  model: "claude-sonnet-4-5",
  system, tools, messages,
});
if (input_tokens > BUDGET) messages = compact(messages);
```

Orçamento (YAML):

```yaml
token_budget:
  per_call_max_input: 45000
  components:
    system: 1500        # cached
    tools: 6000         # cached; subset por categoria
    policy: 30000       # cached
    retrieval: 4000     # top-4 + rerank
    history: 2000       # sumarizado
  output_max: 800
alerts: { cache_hit_rate_min: 0.8 }
```

## Checklist

- [ ] Mapeei cada componente do contexto (tokens e estabilidade)
- [ ] Identifiquei o maior consumidor e a alavanca certa
- [ ] Cache só no prefixo estável e reutilizado no TTL
- [ ] Reduzi sem perder informação relevante (eval de recall)
- [ ] Incluí saída/thinking no orçamento
- [ ] Meço `usage` e taxa de cache hit

## Ver também

- [2.3](./23-tecnicas-prompting.md) · [ESTUDO.md](./ESTUDO.md) · [2.5](./25-cache-breakpoints.md)
- Custo/latência (D4): [`../../04-evaluation-testing-optimization/conteudo/46-custo-latencia.md`](../../04-evaluation-testing-optimization/conteudo/46-custo-latencia.md)
- Exemplo: [`../exemplos/caso-01-cache-layout.md`](../exemplos/caso-01-cache-layout.md)
