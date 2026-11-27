# D3 — Integration (21%)

> 8 objetivos · **maior peso** · [mapa](../../README.md#mapa-dos-objetivos-blueprint)

## O que a prova valida

Least-privilege; authn/authz; aliviar restrição accuracy/latency; instrumentação; retrieval; MCP/API/handoff; progressive discovery; reliability (retry, idempotency, fallback).

## Trilha

| Obj | Arquivo | One-liner |
|-----|---------|-----------|
| 3.1 | [31-least-privilege-tools.md](./31-least-privilege-tools.md) | Remover / restringir / substituir tools |
| 3.2 | [32-authn-authz.md](./32-authn-authz.md) | Credenciais e privilege escalation |
| 3.3 | [33-restricao-desempenho.md](./33-restricao-desempenho.md) | Binding constraint accuracy×latency |
| 3.4 | [34-instrumentacao-monitoramento.md](./34-instrumentacao-monitoramento.md) | Lacuna que deixou falha passar |
| 3.5 | [35-arquitetura-retrieval.md](./35-arquitetura-retrieval.md) | RAG / agentic search / full corpus |
| 3.6 | [36-mecanismo-conexao.md](./36-mecanismo-conexao.md) | MCP × API/CLI × A2A |
| 3.7 | [37-descoberta-progressiva.md](./37-descoberta-progressiva.md) | Progressive vs monolítico |
| 3.8 | [38-confiabilidade-producao.md](./38-confiabilidade-producao.md) | Idempotency, retry, rate-limit |

## Hábitos D3

- Side effect + retry → **idempotency key** (Amostra 2 = B)
- Prompt “verifique antes” ≠ controle enforceable no client wrapper
- Batch não resolve duplicate semantics de ação síncrona

## Checklist

- [ ] Desenhar least-privilege de um agente com 6 tools
- [ ] Classificar falha: timeout pós-execução vs pré
- [ ] Amostra 2 do guia

## Prova

[`../prova/PROVA.md`](../prova/PROVA.md)
