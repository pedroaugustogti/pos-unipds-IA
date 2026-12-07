# Caso 02 — Roteamento de modelos sob teto de custo e SLA

> CCAR-P · D2 · Skill 2.1 (+ D1 1.5) · [2.1](../conteudo/21-selecao-tier-modelo.md) · [1.5](../../01-solution-design-architecture/conteudo/15-decisoes-orientadas-valor.md)

## Contexto

Telecom com 2 M tickets/mês. Metas: custo de IA ≤ R$ 2,00/ticket, p95 ≤ 8 s, qualidade ≥ 90% (eval de 600 tickets rotulados).

## Resultado do eval (valores ilustrativos)

| Opção | Custo/ticket | p95 | Qualidade | Veredito |
|-------|-------------:|----:|----------:|----------|
| Opus em tudo | R$ 3,10 | 14 s | 95% | Viola custo e SLA |
| Haiku em tudo | R$ 0,30 | 2 s | 74% | Viola qualidade |
| Sonnet em tudo | R$ 1,20 | 5 s | 91% | Viável, mas sem margem de custo |
| **Roteador Haiku → Sonnet; Opus só em disputas; cache de políticas** | R$ 0,85 | 4 s | 92% | **Escolhida** |

## Política de roteamento

| Classe | Critério | Tier |
|--------|----------|------|
| FAQ / status | Intenção simples, resposta em KB | Haiku |
| Diagnóstico/cobrança | Multi-passo com dados de conta | Sonnet |
| Disputa/cancelamento com retenção | Ambíguo, alto valor | Opus + revisão humana |
| Falha de validação de schema | Qualquer tier | Escala 1 nível (não por "confiança") |

## Código

```python
import anthropic
client = anthropic.Anthropic()

MODELS = {"haiku": "claude-haiku-4-5", "sonnet": "claude-sonnet-4-5", "opus": "claude-opus-4-5"}

def classify(ticket: str) -> str:
    r = client.messages.create(
        model=MODELS["haiku"], max_tokens=8,
        system="Classifique em: faq, diag, dispute. Responda só com a palavra.",
        messages=[{"role": "user", "content": ticket}],
    )
    label = r.content[0].text.strip().lower()
    return label if label in {"faq", "diag", "dispute"} else "diag"   # default seguro

TIER_BY_CLASS = {"faq": "haiku", "diag": "sonnet", "dispute": "opus"}
ESCALATE = {"haiku": "sonnet", "sonnet": "opus", "opus": None}

def answer(ticket: str) -> dict:
    tier = TIER_BY_CLASS[classify(ticket)]
    while tier:
        out = call_model(MODELS[tier], ticket)           # com cache de políticas
        if validate_schema(out) and passes_business_rules(out):
            return {"tier": tier, "answer": out}
        tier = ESCALATE[tier]                            # escalada por validação determinística
    return {"tier": None, "answer": None, "handoff": "human"}
```

```ts
// seleção offline por eval: menor custo que cumpre piso + SLA
type Row = { tier: string; cost: number; p95: number; quality: number };
export const pick = (rows: Row[], minQ: number, maxP95: number, maxCost: number) =>
  rows.filter(r => r.quality >= minQ && r.p95 <= maxP95 && r.cost <= maxCost)
      .sort((a, b) => a.cost - b.cost)[0]?.tier ?? null;
```

```yaml
# routing-policy.yaml
constraints: { cost_per_ticket_brl: 2.00, p95_s: 8, min_quality: 0.90 }
routes:
  faq:     { tier: haiku,  thinking: off }
  diag:    { tier: sonnet, thinking: off, cache: [system, tools, policy] }
  dispute: { tier: opus,   thinking: { budget_tokens: 4000 }, human_review: true }
fallback: { on: [schema_invalid, rule_violation], action: escalate_one_tier }
reeval: "a cada troca de modelo/versão"
```

## Lições para a prova

- Rejeitar cada alternativa com número: custo, p95 ou qualidade.
- Escalar por **validação determinística**, não por auto-confiança do modelo.
- Opus/thinking só onde o valor por chamada justifica; Haiku para classificar.
- Troca de versão exige rerodar evals.
