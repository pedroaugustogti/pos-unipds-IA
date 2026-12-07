# D3 — Integration (21%)

> 8 objetivos · **maior peso do exame** · [mapa](../../README.md#mapa-dos-objetivos-blueprint) · Fonte: Exam Guide v1.1

## Objetivo

Dominar como **conectar agentes Claude a ferramentas, dados e outros agentes** de forma segura, eficiente e confiável: o que expor (least-privilege), como autenticar/autorizar, como equilibrar accuracy × latency, como observar, como recuperar conhecimento, qual mecanismo de conexão usar, como carregar contexto progressivamente e como evitar efeitos duplicados em produção.

## Conceitos — mapa dos 8 objetivos

| Obj | Arquivo | Pergunta-chave | Resposta em uma linha |
|-----|---------|----------------|-----------------------|
| 3.1 | [31-least-privilege-tools.md](./31-least-privilege-tools.md) | O que remover/restringir/substituir? | Footprint mínimo; restrição **enforceable** perto do recurso; acesso paginado/filtrado |
| 3.2 | [32-authn-authz.md](./32-authn-authz.md) | Onde a credencial vaza / privilégio escala? | Segredo fora do contexto; autorizar no recurso em nome do usuário; sem token passthrough |
| 3.3 | [33-restricao-desempenho.md](./33-restricao-desempenho.md) | Qual alavanca alivia a restrição dominante? | A que ataca o gargalo com **menor custo** na outra dimensão (ex.: caching) |
| 3.4 | [34-instrumentacao-monitoramento.md](./34-instrumentacao-monitoramento.md) | O que teria pego a falha silenciosa? | Traces + métricas por tool + outcome verificado + eval online |
| 3.5 | [35-arquitetura-retrieval.md](./35-arquitetura-retrieval.md) | Full context, RAG ou busca agentic? | Pelo tamanho/volatilidade/estrutura; **estruturado e live = tools** |
| 3.6 | [36-mecanismo-conexao.md](./36-mecanismo-conexao.md) | MCP, API/CLI ou A2A? | Reuso/governança → MCP; integração única/CLI conhecido → direto; tarefa autônoma → subagente |
| 3.7 | [37-descoberta-progressiva.md](./37-descoberta-progressiva.md) | Carregar tudo ou sob demanda? | Metadata → instruções → recursos; núcleo pequeno + periferia |
| 3.8 | [38-confiabilidade-producao.md](./38-confiabilidade-producao.md) | Como retry sem duplicar? | **Idempotency key** + backoff/jitter + fallback preservando a chave |

### Relações entre objetivos

```
3.1 least-privilege ──┬── 3.2 authn/authz (credencial mínima no backend)
                      └── 3.7 progressive discovery (menos tools carregadas)
3.5 retrieval ──── 3.3 performance (profundidade, caching, rerank)
3.6 conexão ────── 3.2 (auth MCP) + 3.7 (custo de definições)
3.8 confiabilidade ── 3.4 instrumentação (detectar duplicata/retry storm)
```

## Hábitos D3 (heurísticas rápidas)

| Sinal no cenário | Reflexo |
|------------------|---------|
| Side effect + retry/timeout | **Idempotency key** no wrapper/servidor (Amostra 2 do guia = **B**) |
| "Instrua o modelo a verificar/não fazer" | Prompt ≠ controle enforceable; mover para wrapper/credencial/hook |
| Batch para ação síncrona | Não resolve duplicidade nem latência interativa |
| Credencial no contexto/log/repo | Tirar do contexto; injetar server-side; redaction |
| Token do usuário repassado ao downstream | Passthrough proibido; token exchange/OBO |
| Latência é o gargalo | Caching, saída curta, paralelismo — antes de trocar tier |
| Acurácia é o gargalo | Prompt/contexto, rerank, reasoning seletivo — antes do maior modelo em tudo |
| Dados estruturados/estado vivo | **Tool/SQL/API**, nunca embeddings |
| Códigos/IDs exatos | Sparse/BM25 (hybrid) |
| Muitas tools/skills raramente usadas | Progressive discovery / tool search |
| 200 OK mas resultado errado | Eval online + métrica de outcome por tool |

## Armadilhas transversais

| Armadilha | Onde aparece |
|-----------|--------------|
| Tratar preferência como restrição dura (ou vice-versa) | 3.3, 3.6 |
| Resposta "mais complexa" parece melhor | Todas — escolha a **mínima** que resolve a causa raiz |
| Mitigação só no prompt | 3.1, 3.2, 3.8 |
| Resolver sintoma (aumentar timeout) em vez de causa (idempotência) | 3.8 |
| "MCP sempre" / "CLI sempre" | 3.6 |
| RAG para tudo | 3.5 |
| Otimizar sem baseline/eval | 3.3, 3.4 |

## Exemplos de apoio

Índice completo em [`../exemplos/README.md`](../exemplos/README.md):

- [mcp-least-privilege-server.md](../exemplos/mcp-least-privilege-server.md) — allowlist MCP (3.1/3.2)
- [rag-contextual-retrieval.md](../exemplos/rag-contextual-retrieval.md) — hybrid + contextual (3.5)
- [retrieval-decision-matrix.md](../exemplos/retrieval-decision-matrix.md) — roteamento RAG/tools (3.5)
- [connection-mechanism-decision.md](../exemplos/connection-mechanism-decision.md) — MCP × CLI × A2A (3.6)
- [progressive-discovery-skill.md](../exemplos/progressive-discovery-skill.md) — skill em camadas (3.7)
- [observabilidade-agentic-otel.md](../exemplos/observabilidade-agentic-otel.md) — traces/métricas (3.4)
- [idempotency-payments.md](../exemplos/idempotency-payments.md) · [.ts](../exemplos/idempotency-payments.ts) — reembolsos (3.8)
- [resilience-retry-fallback.ts](../exemplos/resilience-retry-fallback.ts) — backoff + fallback (3.8)

## Checklist

- [ ] Desenhar least-privilege de um agente com 6 tools
- [ ] Listar vetores de vazamento de credencial e mitigação de confused deputy
- [ ] Escolher alavanca de latência/acurácia com menor custo cruzado
- [ ] Dado um incidente silencioso, apontar o monitor que o detectaria
- [ ] Aplicar a árvore full context × RAG × agentic × tools
- [ ] Comparar MCP × API/CLI × A2A em latência, segurança e estado
- [ ] Classificar falha: timeout **pós-execução** × pré-execução
- [ ] Explicar a Amostra 2 (A–D) do guia

## Ver também

- [README do domínio](../README.md) · [exemplos](../exemplos/README.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- Docs: [Anthropic](https://docs.anthropic.com) · [MCP](https://modelcontextprotocol.io)
