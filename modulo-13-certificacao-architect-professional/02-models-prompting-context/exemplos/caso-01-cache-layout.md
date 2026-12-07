# Caso 01 — Layout de prompt cache: help desk de TI multi-tenant

> CCAR-P · D2 · Skills 2.4 e 2.5 · [2.4](../conteudo/24-contexto-tokens.md) · [2.5](../conteudo/25-cache-breakpoints.md)

## Contexto

Plataforma SaaS de help desk atende 40 empresas, 200 mil chamadas/dia. Custo de entrada alto e p95 de 7 s.

## Diagnóstico

| Componente | Tokens | Estável? | Problema |
|------------|-------:|:--------:|----------|
| Timestamp + nome do usuário (topo do system) | 40 | Não | **Invalida todo o prefixo** |
| System comum (regras, formato) | 1.500 | Sim | — |
| 24 tools | 6.000 | Sim | Ordem variável por serialização |
| Política da empresa (tenant) | 12.000 | Quase | — |
| KB retrieval | 4.000 | Não | top-10 sem rerank |
| Pergunta | 300 | Não | — |

Hit rate observado: ~0%.

## Layout alvo

```text
tools (ordem fixa)
system comum                 ── BP1
política do tenant           ── BP2
histórico até turno N-1      ── BP3 (móvel)
[ctx dinâmico: data, usuário, KB top-4] + pergunta atual   (sem cache)
```

| Métrica | Antes | Depois (ilustrativo) |
|---------|------:|----------------------|
| Hit rate | 0% | ~85% |
| Tokens "novos"/chamada | ~24k | ~4,5k |
| p95 | 7,2 s | ~3,6 s |

## Código

```python
import json

TOOLS = sorted(load_tools(), key=lambda t: t["name"])        # ordem determinística

def build_request(tenant, history, user, question, kb_chunks):
    return dict(
        model="claude-sonnet-4-5",
        max_tokens=700,
        tools=TOOLS,
        system=[
            {"type": "text", "text": SYSTEM_COMMON,
             "cache_control": {"type": "ephemeral"}},                    # BP1
            {"type": "text", "text": tenant.policy_text,
             "cache_control": {"type": "ephemeral"}},                    # BP2
        ],
        messages=[
            *mark_last_stable(history),                                  # BP3
            {"role": "user", "content": [
                {"type": "text", "text": f"<ctx>data={now_iso()} usuario={user.name}</ctx>"},
                {"type": "text", "text": "<kb>" + "\n".join(kb_chunks[:4]) + "</kb>"},
                {"type": "text", "text": question},
            ]},
        ],
    )
```

```ts
// monitor de hit rate com alerta
export function trackCache(u: Usage) {
  const read = u.cache_read_input_tokens ?? 0;
  const write = u.cache_creation_input_tokens ?? 0;
  const total = u.input_tokens + read + write;
  const hit = total ? read / total : 0;
  metrics.gauge("llm.cache_hit_rate", hit);
  if (hit < 0.6) alerts.warn("cache hit rate baixo — verificar prefixo dinâmico");
}
```

```yaml
# cache-policy.yaml
layout:
  - { block: tools,          cache: false, note: "implícito no prefixo; ordem fixa" }
  - { block: system_common,  breakpoint: 1 }
  - { block: tenant_policy,  breakpoint: 2, ttl: 5m }
  - { block: history_stable, breakpoint: 3, moving: true }
  - { block: dynamic_ctx,    cache: false }
rules:
  - "nada dinâmico antes de BP2"
  - "máx. 4 breakpoints"
  - "tools: subconjunto por categoria, nunca embaralhado"
```

## Lições para a prova

- Dado dinâmico no topo é o erro clássico: **mover para depois do breakpoint**.
- Cache compensa com prefixo grande, estável e reusado dentro do TTL.
- Multi-tenant: prefixo comum antes, específico depois.
