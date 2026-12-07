# 3.3 — Restrição de desempenho dominante (accuracy × latency)

> **CCAR-P · D3 Integration (21%) · Skill 3.3**
> Fontes: Exam Guide v1.1 · [Anthropic — Reduce latency](https://docs.anthropic.com/en/docs/test-and-evaluate/strengthen-guardrails/reduce-latency) · [Prompt caching](https://docs.anthropic.com/en/docs/build-with-claude/prompt-caching) · [Choosing a model](https://docs.anthropic.com/en/docs/about-claude/models/choosing-a-model) · [Extended thinking](https://docs.anthropic.com/en/docs/build-with-claude/extended-thinking) · [Streaming](https://docs.anthropic.com/en/docs/build-with-claude/streaming) · [Batch processing](https://docs.anthropic.com/en/docs/build-with-claude/batch-processing) · [Building effective agents](https://www.anthropic.com/engineering/building-effective-agents)

## Objetivo

Quando **uma** dimensão (acurácia **ou** latência) é a restrição vinculante (*binding constraint*), escolher entre mudanças — **profundidade de retrieval, tier de modelo, caching, padrão de chamada** — a que alivia a restrição com **menor custo para a outra dimensão**.

## Conceitos

### Passo 1: identificar a restrição dura

| Sinal no cenário | Restrição vinculante |
|------------------|----------------------|
| "SLA p95 < 2 s", UX interativa/voz/chat ao vivo | **Latência** |
| "Erros custam caro", compliance, saída incorreta tem dano | **Acurácia** |
| Job noturno, relatório assíncrono, backlog | Nenhuma é de tempo → **custo** domina (batch) |

Restrição **dura** (SLA contratual, requisito regulatório) ≠ **preferência** (time "gostaria" de mais rápido). Resolver a dura primeiro; a outra dimensão tolera degradação até um piso.

### Passo 2: mapa de alavancas

| Alavanca | Efeito em acurácia | Efeito em latência | Custo |
|----------|:------------------:|:------------------:|-------|
| **Modelo maior / tier superior** | ↑ | ↑ (pior) | ↑ |
| **Modelo menor/mais rápido** | ↓ (pode ser aceitável) | ↓ (melhor) | ↓ |
| **Extended thinking / mais reasoning effort** | ↑ | ↑ (pior) | ↑ tokens |
| **Prompt caching** (prefixo estável) | = | ↓ TTFT, ↓ custo | ↓↓ |
| **Streaming** | = | ↓ latência **percebida** | = |
| **Retrieval mais profundo (top_k↑)** | ↑ (até certo ponto) | ↑ + mais tokens | ↑ |
| **Retrieval mais raso / reranking** | ≈ (rerank mantém) | ↓ | ↓ |
| **Paralelizar tool calls independentes** | = | ↓ | = |
| **Reduzir tokens de saída** (formato conciso, `max_tokens`) | = | ↓↓ (saída domina latência) | ↓ |
| **Batch API** | = | ↑↑ (até 24 h) | ↓ (~50%) |
| **Roteamento por complexidade** (modelo pequeno → escalar) | ≈ | ↓ médio | ↓ |
| **Few-shot / prompt melhor** | ↑ | leve ↑ | leve ↑ |

### Passo 3: escolher a **menor penalidade na outra dimensão**

**Se latência é a restrição (e acurácia está ok):**
1. Caching do prefixo estável (grátis em acurácia).
2. Reduzir saída (formato estruturado enxuto).
3. Paralelizar tools; streaming.
4. Só então trocar para modelo menor — e **medir** acurácia em eval.

**Se acurácia é a restrição (e latência tem folga):**
1. Melhorar prompt/few-shot/contexto (barato).
2. Retrieval: contextual retrieval + rerank, ajustar top_k.
3. Reasoning/thinking sob demanda (só nos casos difíceis — roteamento).
4. Modelo maior apenas no subconjunto difícil (cascade).

**Se ambas apertam:** **cascade/roteamento** — modelo rápido responde o caso fácil; escala só o difícil; cache no prefixo; retrieval híbrido com rerank.

### Fatos que ancoram decisões

- **Latência de LLM ≈ TTFT + (tokens de saída × tempo/token)** — reduzir **saída** costuma pesar mais que reduzir entrada.
- **Caching** reduz TTFT e custo do prefixo, **sem** afetar acurácia (se o prefixo não mudar) — ver D2.
- **Batch** nunca resolve latência interativa; resolve custo/volume.
- **Mais contexto ≠ mais acurácia**: acima de certo ponto, ruído e "lost in the middle" prejudicam.
- **Streaming** não reduz tempo total, só o percebido — não resolve SLA de resposta completa.

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| Trocar para o maior modelo quando latência é a restrição | Piora a restrição vinculante |
| Trocar para o menor modelo quando acurácia é a restrição | Piora a restrição vinculante |
| Usar batch para tráfego interativo | Latência de horas |
| Aumentar `top_k` indiscriminadamente | Mais tokens/latência, ganho marginal ou negativo |
| Streaming como "solução" de SLA de resposta completa | Só latência percebida |
| Ignorar caching quando prefixo é grande e repetido | Alívio quase gratuito |
| Otimizar sem baseline/eval | Pode regredir acurácia silenciosamente (ver D4) |
| Mudar várias alavancas ao mesmo tempo | Impossível atribuir efeito |

**Heurística de prova:** a resposta correta é a que **ataca a restrição vinculante** e cita/implica **custo mínimo** na outra dimensão (ex.: caching > troca de tier).

## Exemplo corporativo

**Varejo — assistente de loja (voz, SLA 1,5 s no 1º token; acurácia de preço crítica):**

| Medição | Valor |
|---------|-------|
| Prompt do sistema + catálogo fixo | 12k tokens, idêntico por chamada |
| p95 TTFT | 3,1 s |
| Acurácia preço | 98% (aceitável) |

- Restrição vinculante: **latência** (acurácia tem folga).
- Escolha: **prompt caching** do prefixo (12k) + streaming para TTS + saída JSON compacta. Resultado esperado: TTFT p95 < 1,2 s, acurácia inalterada.
- Rejeitadas: modelo maior (↑latência), top_k↑ (↑tokens), batch (assíncrono).
- Se ainda faltar: roteamento — perguntas FAQ para modelo pequeno, preço/estoque via tool com modelo médio.

```ts
// Cascade simples: barato primeiro, escala só se baixa confiança verificável
async function answer(q: string) {
  const fast = await call({ model: "small", q, maxTokens: 256 });
  if (passesDeterministicCheck(fast)) return fast;          // ex.: schema/regex/lookup
  return call({ model: "large", q, thinkingBudget: 2000 });
}
```

> Confiança auto-reportada é fraca; prefira verificação determinística (schema, lookup, tool) como gatilho de escalada.

## Checklist

- [ ] Classifico o cenário: latência × acurácia × custo, dura × preferência
- [ ] Listo 3 alavancas de latência e 3 de acurácia com seus custos cruzados
- [ ] Sei por que caching é a alavanca "barata" típica
- [ ] Sei quando batch/streaming **não** resolvem
- [ ] Proponho cascade quando ambas apertam

## Ver também

- [3.5 Retrieval](./35-arquitetura-retrieval.md) · [3.7 Descoberta progressiva](./37-descoberta-progressiva.md) · [3.8 Confiabilidade](./38-confiabilidade-producao.md)
- Contexto/caching: [D2 — Models, Prompting & Context](../../02-models-prompting-context/)
- [ESTUDO.md](./ESTUDO.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
