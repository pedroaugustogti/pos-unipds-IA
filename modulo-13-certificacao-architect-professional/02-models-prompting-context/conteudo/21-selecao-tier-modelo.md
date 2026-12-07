# 2.1 — Seleção de tier de modelo

> **CCAR-P · D2 Models/Prompting/Context · 2.1**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Models overview](https://docs.anthropic.com/en/docs/about-claude/models/overview) · [Pricing](https://www.anthropic.com/pricing) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Escolher o tier Claude que satisfaz **latência, custo e qualidade** de um caso de uso e **explicar por que cada alternativa falha**. A prova não pede decorar versões, e sim raciocinar por trade-off e **validar por eval**.

## Conceitos-chave

### Tiers (família Claude)

| Tier | Perfil | Bom para | Evite quando |
|------|--------|----------|--------------|
| **Haiku** | Mais rápido e barato | Classificação, roteamento, extração simples, moderação, sub-tarefas de alto volume, respostas em tempo real | Raciocínio multi-passo difícil, código complexo, julgamento ambíguo |
| **Sonnet** | Equilíbrio custo/qualidade (cavalo de batalha) | Agentes, código, RAG, análise, geração de qualidade em volume | Latência crítica sub-segundo em escala enorme; ou tarefas que exigem o máximo de raciocínio |
| **Opus** | Máxima capacidade | Problemas difíceis, planejamento de agentes longos, revisão crítica, síntese complexa | Alto volume com baixo valor por chamada; SLA de latência apertado |

> Nomes/versões mudam (ex.: 4.x, 4.5). Princípio estável: **escolher o menor tier que passa no eval** com margem.

### Eixos de decisão

| Eixo | Pergunta | Se restritivo |
|------|----------|---------------|
| **Latência** | p95 alvo? Interativo ou assíncrono? | Tier menor, streaming, cache, menos thinking |
| **Custo** | Orçamento por unidade × volume? | Tier menor, cache, batch, roteamento |
| **Qualidade** | Mínimo aceitável medido em eval? | Tier maior ou melhor prompt/contexto |
| **Capacidade** | Janela de contexto, tools, visão, thinking exigidos? | Verificar suporte do modelo |
| **Disponibilidade** | Existe na superfície/região escolhida? | Ver [1.6](../../01-solution-design-architecture/conteudo/16-superficie-runtime.md) |

### Padrões de combinação

| Padrão | Descrição |
|--------|-----------|
| **Roteamento** | Haiku classifica; encaminha fácil→Haiku/Sonnet, difícil→Opus |
| **Cascata** | Tenta tier barato; escala se confiança/validação falha (**validação determinística**, não auto-confiança) |
| **Orquestrador forte + workers baratos** | Opus planeja/sintetiza; Haiku/Sonnet executam subtarefas |
| **Eval-first** | Rodar o mesmo golden set nos 3 tiers e escolher pelo menor custo que atinge o piso |

### Antes de subir de tier, tente

1. Melhorar o **prompt** (especificação, exemplos few-shot) — [2.2](./22-diagnostico-system-prompt.md), [2.3](./23-tecnicas-prompting.md).
2. Melhorar **contexto** (retrieval, ordem) — [2.4](./24-contexto-tokens.md).
3. Ajustar **effort/thinking** — [2.6](./26-reasoning-lifecycle.md).
4. Só então trocar tier.

### Migração de versão

Trocar de versão/tier **muda comportamento**: rerrodar evals, comparar custo e formato de saída antes de promover (ver D4 [4.7](../../04-evaluation-testing-optimization/conteudo/47-migracao-versao-modelo.md)).

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| "Usar Opus em tudo por segurança" | Custo/latência violam teto/SLA; justificar por necessidade |
| "Haiku em tudo para economizar" | Pode violar piso de qualidade; medir |
| Escolher tier por "tamanho do documento" | Janela de contexto é capacidade, não critério único |
| Subir tier para corrigir prompt ambíguo | Primeiro corrigir especificação |
| Cascata decidida por auto-confiança do modelo | Usar validação determinística/eval |
| Esquecer que latência interativa ≠ batch | Batch para offline; streaming/tier menor para interativo |
| Não explicar por que as alternativas falham | A prova pede rejeição fundamentada |

## Exemplo corporativo

**Marketplace de e-commerce — moderação de avaliações (5 M/dia) e assistente de vendedores.**

| Caso | Requisito | Tier | Por que não os outros |
|------|-----------|------|----------------------|
| Moderação de reviews | < 1 s, custo ínfimo, ≥ 96% F1 | **Haiku** | Sonnet/Opus: custo × 5 M/dia estoura teto sem ganho no eval |
| Assistente de vendedor (respostas com catálogo) | 3–5 s, alta qualidade | **Sonnet** | Haiku: 81% < piso 90%; Opus: p95 > SLA e custo |
| Análise de disputas complexas (poucas/dia) | Máx. qualidade, tempo livre | **Opus** | Sonnet errou casos ambíguos no eval; volume baixo absorve custo |

Detalhe em [`../exemplos/caso-02-roteamento-modelos.md`](../exemplos/caso-02-roteamento-modelos.md).

## Snippet de código

Seleção por eval (Python):

```python
TIERS = {  # preços ilustrativos por 1M tokens (in/out) — confirmar na página de pricing
    "haiku":  {"model": "claude-haiku-4-5",  "cost": (1.0, 5.0)},
    "sonnet": {"model": "claude-sonnet-4-5", "cost": (3.0, 15.0)},
    "opus":   {"model": "claude-opus-4-5",   "cost": (5.0, 25.0)},
}

def pick_tier(eval_results: dict[str, dict], min_quality: float, p95_sla_s: float) -> str | None:
    ok = [
        (r["cost_per_call"], t) for t, r in eval_results.items()
        if r["quality"] >= min_quality and r["p95_s"] <= p95_sla_s
    ]
    return min(ok)[1] if ok else None   # menor custo que cumpre piso + SLA
```

Roteador (TypeScript):

```ts
import Anthropic from "@anthropic-ai/sdk";
const client = new Anthropic();

async function route(ticket: string): Promise<"easy" | "hard"> {
  const r = await client.messages.create({
    model: "claude-haiku-4-5",
    max_tokens: 5,
    system: "Responda apenas 'easy' ou 'hard'.",
    messages: [{ role: "user", content: ticket }],
  });
  const t = (r.content[0] as any).text.trim().toLowerCase();
  return t === "hard" ? "hard" : "easy";      // default seguro e barato
}
```

Política em YAML:

```yaml
model_policy:
  moderation:  { tier: haiku,  max_p95_s: 1,  min_f1: 0.96 }
  seller_chat: { tier: sonnet, max_p95_s: 5,  min_quality: 0.90, cache: true }
  disputes:    { tier: opus,   effort: high,  human_review: true }
  fallback_on: "schema_validation_failed"   # não "baixa confiança"
```

## Checklist

- [ ] Defini piso de qualidade, SLA e teto de custo antes de escolher
- [ ] Comparei tiers com eval no mesmo golden set
- [ ] Justifiquei a rejeição de cada tier alternativo
- [ ] Tentei prompt/contexto/effort antes de subir de tier
- [ ] Confirmei disponibilidade do modelo na superfície/região
- [ ] Cascata usa validação determinística

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [2.2](./22-diagnostico-system-prompt.md)
- [1.5 — Decisões por valor](../../01-solution-design-architecture/conteudo/15-decisoes-orientadas-valor.md)
- Exemplo: [`../exemplos/caso-02-roteamento-modelos.md`](../exemplos/caso-02-roteamento-modelos.md)
- Guia PT: [Exam Guide PT-BR](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
