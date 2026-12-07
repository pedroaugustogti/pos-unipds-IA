# 1.5 — Decisões arquiteturais orientadas a valor

> **CCAR-P · D1 Solution Design and Architecture · 1.5**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Selecionar a opção que **maximiza resultado de negócio mensurável** sob um **teto de custo e SLA**, pesando funcionalidades contra os **pilares de valor**: **eficiência**, **transformação**, **produtividade**, **custo da solução** e **SLAs**. A prova valoriza decisões **quantificadas** e a rejeição de features "legais" sem retorno.

## Conceitos-chave

### Pilares de valor

| Pilar | Pergunta | Métrica típica |
|-------|----------|----------------|
| **Eficiência** | Reduz custo/tempo de um processo existente? | Custo por ticket, AHT, % automação |
| **Transformação** | Habilita algo antes inviável (novo produto/processo)? | Receita nova, novo segmento atendido |
| **Produtividade** | Aumenta output por pessoa? | Tickets/analista, PRs/dev, horas economizadas |
| **Custo da solução** | Quanto custa operar (tokens, infra, revisão humana, manutenção)? | $/transação, TCO |
| **SLAs** | Atende latência/disponibilidade/qualidade acordadas? | p95, uptime, taxa de erro, tempo de resposta |

### Como decidir

1. Fixar **restrições duras**: teto de custo/unidade, SLA de latência, requisito de qualidade mínima, compliance.
2. Estimar **valor por unidade** (economia ou receita) e **custo por unidade** (tokens + revisão humana + infra).
3. Descartar opções que violam restrição dura.
4. Entre as viáveis, maximizar `valor líquido = valor × volume − custo × volume − custo fixo`.
5. Incluir **custo oculto**: revisão humana de falsos positivos, retrabalho, manutenção de prompts, evals.

### Alavancas de custo/latência

| Alavanca | Efeito | Observação |
|----------|--------|-----------|
| Tier menor (Haiku) para roteamento/classificação | ↓ custo, ↓ latência | Validar qualidade com eval |
| Prompt caching | ↓ custo/latência em prefixos repetidos | Ver [2.5](../../02-models-prompting-context/conteudo/25-cache-breakpoints.md) |
| Batch API | ↓ custo (desconto) em trabalho não urgente | Incompatível com SLA interativo |
| Reduzir contexto/retrieval seletivo | ↓ tokens | Sem perder informação relevante |
| Limitar thinking/effort | ↓ tokens de saída/latência | Só se qualidade permanecer |
| Roteamento por dificuldade | Tier alto só nos casos difíceis | Cascata |

### Feature vs. valor

Feature só entra se **move um pilar mensurável** dentro do teto. "Multi-agente", "thinking máximo", "contexto de 1M" são **meios**, não valor.

### Teto de custo — raciocínio

Se o ticket custa R$ 12 manualmente e o teto de IA é R$ 2/ticket:

- Opção A (Opus + thinking alto em tudo): R$ 3,10/ticket → **viola teto**.
- Opção B (Haiku roteia; Sonnet resolve 85%; humano 15%): R$ 1,40 → viável.
- Opção C (só Haiku): R$ 0,30, mas qualidade 71% < mínimo 90% → **viola qualidade**.

Escolha: **B**. (Os números do exemplo são ilustrativos; na prova, confira o enunciado.)

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| Escolher a opção "mais poderosa" | Mais capaz ≠ maior valor; custo/latência contam |
| Ignorar custo da revisão humana | Entra no TCO |
| Otimizar custo violando SLA/qualidade | Restrição dura vence otimização |
| Valor vago ("melhora experiência") sem métrica | Preferir opção com resultado mensurável |
| Batch para fluxo interativo | Batch é assíncrono |
| Medir só custo de token | Incluir infra, avaliação, manutenção, retrabalho |
| Confundir feature nova com valor | Mapear feature → pilar → métrica |

## Exemplo corporativo

**Central de atendimento de telecom (2 M tickets/mês).** Objetivos: reduzir custo/ticket 40%, p95 de primeira resposta < 8 s, CSAT ≥ 4,2.

| Opção | Custo/ticket | p95 | Qualidade | Veredito |
|-------|-------------|-----|-----------|----------|
| Opus + thinking em tudo | alto | 22 s | 95% | Viola SLA/custo |
| Haiku em tudo | muito baixo | 2 s | 74% | Viola qualidade |
| Roteamento Haiku→Sonnet + humano no resto + cache de políticas | médio | 5 s | 92% | **Escolhida** |

Detalhe do roteamento em [`../../02-models-prompting-context/exemplos/caso-02-roteamento-modelos.md`](../../02-models-prompting-context/exemplos/caso-02-roteamento-modelos.md).

## Snippet de código

Calculadora de valor líquido (Python):

```python
from dataclasses import dataclass

@dataclass
class Option:
    name: str
    cost_per_unit: float        # tokens + infra + revisão humana amortizada
    p95_s: float
    quality: float              # medido em eval
    automation_rate: float      # % resolvido sem humano

def evaluate(opts, volume, manual_cost, cost_ceiling, sla_p95, min_quality, fixed=0.0):
    viable = []
    for o in opts:
        if o.cost_per_unit > cost_ceiling or o.p95_s > sla_p95 or o.quality < min_quality:
            continue
        savings = volume * o.automation_rate * manual_cost
        spend = volume * o.cost_per_unit + fixed
        viable.append((savings - spend, o.name))
    return max(viable, default=None)
```

Registro da decisão (YAML):

```yaml
decision: route_haiku_sonnet
constraints: { cost_ceiling_brl: 2.0, p95_s: 8, min_quality: 0.90 }
pillars: { efficiency: "-40% custo/ticket", sla: "p95 5s", productivity: "+30% tickets/analista" }
rejected:
  - { option: opus_all, reason: "viola custo e SLA" }
  - { option: haiku_all, reason: "qualidade 0.74 < 0.90" }
measure: [cost_per_ticket, p95, csat, escalation_rate]
```

## Checklist

- [ ] Restrições duras (custo, SLA, qualidade, compliance) antes de comparar
- [ ] Cada feature mapeada a pilar + métrica
- [ ] TCO inclui revisão humana, infra e manutenção
- [ ] Alavancas aplicadas: tier, cache, batch, retrieval, effort
- [ ] Justifiquei por que as alternativas falham
- [ ] Defini como medir após o go-live

## Ver também

- [1.4](./14-orquestrador-subagente.md) · [ESTUDO.md](./ESTUDO.md) · [1.6](./16-superficie-runtime.md)
- Tier de modelo: [`../../02-models-prompting-context/conteudo/21-selecao-tier-modelo.md`](../../02-models-prompting-context/conteudo/21-selecao-tier-modelo.md)
- Custo/latência (D4): [`../../04-evaluation-testing-optimization/conteudo/46-custo-latencia.md`](../../04-evaluation-testing-optimization/conteudo/46-custo-latencia.md)
- [Pricing](https://www.anthropic.com/pricing)
