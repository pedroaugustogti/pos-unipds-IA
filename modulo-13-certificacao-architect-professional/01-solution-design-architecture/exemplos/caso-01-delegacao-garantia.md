# Caso 01 — Matriz de delegação: sinistros de garantia estendida

> CCAR-P · D1 · Skill 1.1 · [conteúdo](../conteudo/11-delegacao-claude-humanos.md)

## Contexto

Seguradora com 40 mil pedidos/mês. Hoje 100% manual (custo médio R$ 38/pedido, SLA 9 dias). Meta: SLA 24 h para casos simples sem elevar risco regulatório (SUSEP) nem fraude.

## Requisitos e restrições

| Tipo | Requisito |
|------|-----------|
| Dura | Negativa deve ser decidida e assinada por analista habilitado (accountability regulatória) |
| Dura | Pagamento é irreversível após liquidação |
| Dura | Valores calculados devem ser reproduzíveis/auditáveis |
| Preferência | Reduzir fila humana a < 25% dos casos |

## Matriz de delegação

| # | Etapa | Destino | Reversível | Stake | Justificativa |
|---|-------|---------|:---------:|:-----:|---------------|
| 1 | Receber/normalizar pedido | Sistema | Sim | Baixo | Webhook + schema |
| 2 | Extrair campos de NF/laudo (PDF) | **Claude** | Sim | Baixo | Não estruturado; revalidado na etapa 3 |
| 3 | Validar vigência/cobertura/prazo | Sistema | Sim | Médio | Datas e regras exatas |
| 4 | Calcular indenização | Sistema | Sim | Alto | Número → código/tabela versionada |
| 5a | Aprovar ≤ R$ 1.500 sem flags | Sistema (regra) | Parcial | Médio | Alçada determinística |
| 5b | Aprovar > alçada | **Colaborativo** | Não | Alto | Claude resume evidências, analista decide |
| 5c | Negar cobertura | **Colaborativo** | Não* | Alto | Direito de contestação; accountability humana |
| 5d | Suspeita de fraude | **Humano** (SIU) | Não | Alto | Julgamento investigativo |
| 6 | Pagar | Sistema + gate | **Não** | Alto | Só após aprovação registrada |
| 7 | Comunicar cliente | Claude + template | Sim | Médio | Números injetados por código |

\* reversível apenas por processo formal de recurso.

## Código

```yaml
# delegation-matrix.yaml
version: 3
steps:
  extract_fields:   { owner: claude,  model_tier: haiku, output_schema: schemas/claim_facts.v2.json }
  validate_coverage:{ owner: system,  impl: rules/coverage.sql }
  compute_payout:   { owner: system,  impl: rules/payout_table.v7.py }
  decide:
    owner: system_or_human
    auto_if: "amount_brl <= 1500 AND coverage_active AND NOT is_denial AND fraud_flags == []"
    else: human_review
  pay:
    owner: system
    gate: { type: human_approval, required_when: "always", approver_role: claims_analyst }
  notify_customer:
    owner: claude
    template: templates/claim_update.pt-BR.j2
    numbers_from: system       # nunca gerados pelo modelo
```

```ts
// gate.ts — a confiança do modelo nunca remove um gate
export function decide(f: Facts): "AUTO" | "REVIEW" | "SIU" {
  if (f.fraudFlags.length) return "SIU";
  if (f.isDenial || f.amountBRL > 1500 || !f.coverageActive) return "REVIEW";
  return f.llmConfidence !== undefined && f.llmConfidence < 0.7 ? "REVIEW" : "AUTO";
}
```

```python
# extração: Claude propõe campos; código valida e persiste
from pydantic import BaseModel, field_validator

class ClaimFacts(BaseModel):
    invoice_date: str
    claimed_amount_brl: float
    product_sku: str

    @field_validator("claimed_amount_brl")
    @classmethod
    def positive(cls, v):
        if v <= 0: raise ValueError("amount must be > 0")
        return v

def payout(facts: ClaimFacts, table: dict) -> float:
    # número calculado por código, nunca pelo LLM
    return min(facts.claimed_amount_brl, table[facts.product_sku]["max_payout"])
```

## Resultado esperado

- ~62% automáticos (5a), ~33% colaborativos, ~5% fraude/humano (valores ilustrativos).
- SLA dos simples: < 24 h; custo/pedido cai; todo pagamento é auditável (quem aprovou, qual tabela v7).

## Lições para a prova

- Justificar por **reversibilidade + stakes + accountability**, nunca por "o modelo é bom".
- Gate **pré-execução** apenas em pagamento/negativa; leitura/extração/rascunho ficam autônomos.
- Limiar de confiança só **adiciona** revisão; não substitui regra determinística.
