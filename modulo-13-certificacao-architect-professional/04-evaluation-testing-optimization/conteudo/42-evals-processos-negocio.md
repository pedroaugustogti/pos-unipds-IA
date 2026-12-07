# 4.2 — Derivar avaliações de processos de negócio

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.2**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Define success criteria*, *Develop test cases*)

## Objetivo de aprendizado

Decidir o que constitui uma **avaliação válida** para uma decisão (trocar modelo/prompt, liberar release), **derivando critérios de sucesso do outcome de negócio**, combinando **métodos mistos** e mantendo **sets de tuning e de teste separados**.

## O que a prova valida

- Critério de sucesso nasce do **resultado de negócio** (FCR, tempo de ciclo, erro fiscal evitado), não de "o texto parece bom".
- Critérios **específicos, mensuráveis, alcançáveis, relevantes** e **multidimensionais**.
- **Mistura de métodos**: grading por código + LLM judge + revisão humana, cada um onde é forte.
- **Separação tune vs test**: o set usado para iterar prompt não pode ser o set que decide o release.

## Analogia

Provas escolares: se o aluno vê o gabarito enquanto estuda, a nota da prova não diz nada sobre aprendizado. O **set de teste** é a prova; o **set de tuning** é o caderno de exercícios.

## Conceitos-chave

### Do outcome ao critério

| Passo | Pergunta | Exemplo (suporte a clientes) |
|-------|----------|------------------------------|
| 1. Outcome | O que o negócio ganha/perde? | Reduzir reabertura de ticket |
| 2. Comportamento observável | O que o sistema faz para causar isso? | Resolve no 1º contato com ação correta |
| 3. Critério mensurável | Número + limiar + população | FCR ≥ 80% em tickets Tier-1; 0 reembolsos fora de policy |
| 4. Restrições duras | O que nunca pode piorar? | Zero ação irreversível sem aprovação; p95 ≤ 15 s |
| 5. Piso de qualidade | Mínimo aceitável por fatia | Nenhuma fatia (idioma/produto) < 70% |

### Métodos de avaliação (mistos)

| Método | Forte em | Fraco em | Custo |
|--------|----------|----------|-------|
| **Código** (exact match, regex, schema, tool-call correto) | Objetivo, rápido, determinístico | Respostas abertas | Baixo |
| **LLM-as-judge** com rubrica | Qualidade aberta, escala | Bias, drift (ver [4.3](./43-llm-as-judge.md)) | Médio |
| **Humano** | Gold standard, calibra judge | Lento, caro, inconsistente entre revisores | Alto |
| **Outcome de produção** (A/B, CSAT, reabertura) | Verdade de negócio | Lento, ruidoso, confundido | Alto/lento |

Regra prática (docs Anthropic): preferir o método **mais rápido e confiável**; **volume de casos automatizáveis > poucos casos perfeitos**; usar humano para **calibrar** o judge, não para tudo.

### Origem dos casos

- **Logs reais** anonimizados (distribuição de produção).
- **Casos de borda/adversariais** sintéticos (injeção, fora de escopo, ambiguidade).
- **Incidentes passados** → viram casos de regressão permanentes.
- **Especialistas de domínio** definem o gabarito dos casos difíceis.

### Tune vs test (higiene de dados)

| Set | Uso | Pode olhar o erro? | Pode ajustar prompt com ele? |
|-----|-----|--------------------|------------------------------|
| **Tune / dev** | Iterar prompts, few-shots, rubrica | Sim | Sim |
| **Test / holdout** | Decisão de release / troca de modelo | **Só no final** | **Não** |
| **Regressão** | Casos de incidentes, rodados sempre | Sim | Sim, mas nunca remover |

Vazamento: few-shot copiado do set de teste, ou rubrica ajustada até "passar" no holdout → holdout contaminado → trocar por set novo.

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Usar as mesmas 50 conversas para ajustar o prompt e validar o release" | Overfitting; sem holdout |
| "Critério: respostas 'úteis e bem escritas'" | Não mensurável, não ligado a outcome |
| "Só LLM judge, sem humano" | Sem calibração; bias não detectado |
| "Só humano" | Não escala; não serve como gate de CI |
| "Benchmark público genérico decide a troca de modelo" | Não reflete a distribuição/risco do seu processo |
| "Média de nota 1–5 como único critério" | Ignora restrições duras (ação irreversível errada pesa mais) |

## Exemplo corporativo

**Banco — triagem de contestação de cartão.** Outcome: reduzir tempo de resolução sem aumentar perda por fraude aceita.

- Critérios: `precisão da classificação ≥ 94%`, `falso-aprovado (fraude aceita) ≤ 0,5%` (restrição dura), `tempo mediano ≤ 2 min`.
- Métodos: **código** (categoria correta, JSON válido), **judge** (justificativa coerente com política), **humano** (amostra de 5% calibra o judge; 100% dos "aprovados com valor alto").
- Sets: 600 casos de tuning (70% logs, 30% sintéticos), **300 holdout** congelados com hash, 40 casos de regressão de incidentes.
- Decisão de trocar modelo: só se holdout atende **todos** os critérios e nenhuma fatia (tipo de comerciante) cai abaixo do piso.

## Snippets

Divisão determinística (hash) → reprodutível e sem vazamento entre execuções:

```python
import hashlib

def split_of(case_id: str, test_frac: float = 0.3) -> str:
    h = int(hashlib.sha256(case_id.encode()).hexdigest(), 16) % 10_000
    return "test" if h < test_frac * 10_000 else "tune"
```

Critérios de release como código:

```yaml
release_gate:
  must_pass_all:
    - {metric: classification_accuracy, op: ">=", value: 0.94, set: test}
    - {metric: false_approve_rate,      op: "<=", value: 0.005, set: test}
    - {metric: p95_seconds,             op: "<=", value: 15,   set: test}
  slice_floor: {metric: classification_accuracy, min: 0.88, by: merchant_type}
  never_tune_on: [test]
```

Exemplos completos: [`../exemplos/eval_harness.py`](../exemplos/eval_harness.py) · [`../exemplos/cases/refund-support.jsonl`](../exemplos/cases/refund-support.jsonl).

## Checklist

- [ ] Transformar um outcome em critério mensurável com limiar e população
- [ ] Escolher método (código / judge / humano) por tipo de critério
- [ ] Explicar tune vs test vs regressão e como evitar vazamento
- [ ] Listar restrições duras que não entram em média

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 4.1](./41-lacunas-avaliacao.md) · [→ 4.3](./43-llm-as-judge.md)
- Anthropic docs: *Develop test cases*, *Using the Evaluation Tool*
- D1: [1.5 Decisões orientadas a valor](../../01-solution-design-architecture/conteudo/15-decisoes-orientadas-valor.md)
