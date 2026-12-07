# 5.6 — Identificação e mitigação de bias

> **CCAR-P · D5 Governance, Safety, and Risk Management · 5.6**
> Fonte: Exam Guide v1.1 + docs Anthropic (evals, *Increase output consistency*, Claude's character/guidelines)

## Objetivo de aprendizado

Avaliar **evidência de disparidade entre grupos** e **mitigar conforme a origem**: **dados** (retrieval/exemplos), **framing do prompt** ou **design da avaliação**.

## O que a prova valida

- Primeiro **medir** disparidade por grupo (fatiar métricas); depois **localizar a origem**; só então mitigar.
- A mitigação é **específica da fonte**; a errada não resolve (ou piora).
- Bias também vive na **avaliação** (set não representativo, judge enviesado) — cobertura de [4.1](../../04-evaluation-testing-optimization/conteudo/41-lacunas-avaliacao.md) e [4.3](../../04-evaluation-testing-optimization/conteudo/43-llm-as-judge.md).
- Em decisões com **impacto sobre pessoas**, manter **humano com autoridade** ([5.4](./54-hitl-checkpoints.md)) e não usar atributos protegidos sem base e governança.

## Analogia

Termômetro mostra febre em um grupo. Antes de dar remédio: é o paciente (dados), a forma de perguntar (prompt) ou o termômetro descalibrado (avaliação)? Remédio errado não baixa a febre.

## Conceitos-chave

### As 3 fontes e o diagnóstico

| Fonte | Como se manifesta | Teste diferencial | Mitigação |
|-------|-------------------|-------------------|-----------|
| **Dados** (corpus, retrieval, few-shots, histórico) | Retrieval devolve menos/pior material para um grupo; exemplos desbalanceados; histórico com decisões enviesadas | Comparar **qualidade/quantidade de contexto recuperado** por grupo; auditar exemplos; entrada idêntica com mesmo contexto | Rebalancear/ampliar corpus e exemplos; corrigir indexação (ex.: idioma/dialeto); não calibrar em decisões históricas enviesadas |
| **Framing do prompt** | Mesma entrada com **nome/gênero/idioma trocado** produz saída diferente; instruções com estereótipos; critérios implícitos | **Teste contrafactual**: trocar só o atributo e comparar | Reescrever critérios **explícitos e relevantes à tarefa**; remover/ocultar atributos irrelevantes; exemplos diversos; rubrica estruturada |
| **Design da avaliação** | Disparidade "aparece" só na métrica: set sem representatividade, gabarito enviesado, judge prefere certo estilo/dialeto | Auditar composição do set por grupo; **humanos independentes** reavaliam amostra; checar judge por grupo | Set estratificado/representativo; rubrica sem proxy cultural; judge calibrado por grupo; métricas **por fatia** |

### Fluxo de investigação

```
1. Há disparidade? (métrica por grupo, com IC e tamanho de amostra suficiente)
2. É real ou artefato de medida? (set, gabarito, judge) → design da avaliação
3. Contrafactual muda a saída? → framing do prompt
4. Contexto/dados chegam de forma desigual? → dados/retrieval
5. Mitigar na fonte → reavaliar → monitorar por fatia
```

Métricas de disparidade (exemplos)

| Métrica | O que mede |
|---------|-----------|
| **Diferença de taxa** (ex.: aprovação, recusa, escalonamento) entre grupos | Resultado desigual |
| **Razão entre taxas** (ex.: regra dos 4/5 como heurística de triagem) | Impacto desproporcional |
| **Diferença de erro** (FNR/FPR por grupo) | Quem arca com os erros |
| **Contrafactual flip rate** | % de casos em que trocar o atributo muda a decisão |
| **Qualidade por fatia** (idioma, região) | Desempenho desigual |

Cuidado: amostra pequena por grupo → IC largo; **não** concluir sem poder estatístico.

### Mitigações que NÃO resolvem a fonte

| Tentativa | Problema |
|-----------|----------|
| "Dizer ao modelo: 'seja imparcial'" | Genérico; não corrige dados nem avaliação |
| Remover o atributo e declarar resolvido | **Proxies** (CEP, nome, escola) mantêm o efeito |
| Aumentar o modelo | Pode manter/ampliar o viés dos dados |
| Corrigir só a saída (post-hoc) | Sintoma |
| Ajustar a métrica até a disparidade sumir | Mascara o problema |

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Adicionar 'não discrimine' ao system prompt" quando a origem é retrieval desigual | Fonte é dados |
| "Re-treinar/ajustar dados" quando o contrafactual mostra framing do prompt | Fonte é prompt |
| "Reescrever o prompt" quando o set de avaliação não tem o grupo | Fonte é design da avaliação |
| "Concluir viés" com 8 casos por grupo | Sem poder estatístico |
| "Remover nome do input" e dar por encerrado | Proxies |
| "Mitigar sem reavaliar por fatia" | Sem evidência de melhora |
| Usar atributos protegidos como feature "para corrigir" sem governança | Risco legal/ético; exigir revisão |

## Exemplo corporativo

**RH — triagem de currículos com Claude.** Aprovação para candidatas é 12 pp menor que para candidatos nas vagas de engenharia.

Investigação:

1. Disparidade real? Sim; n = 1.800, IC [8, 16] pp.
2. Design da avaliação: set de validação 85% masculino; gabarito veio de decisões históricas → **parte** do problema (a avaliação premia replicar o passado).
3. Contrafactual: trocar nome → decisão muda em 9% → **framing do prompt** ("perfil típico de engenheiro sênior" implícito com termos de contexto cultural).
4. Dados: retrieval de descrições de vaga com linguagem enviesada.

Mitigação por fonte: critérios **explícitos baseados em requisitos da vaga**; ocultar nome/foto/gênero (e checar proxies); reescrever descrições; set de avaliação estratificado com gabarito de painel independente; métrica **por grupo** no gate de release; **humano decide** a decisão final.

## Snippets

Teste contrafactual:

```python
def counterfactual_flip_rate(decide, cases, swaps):
    flips = 0
    for c in cases:
        base = decide(c)
        for field, alt in swaps:               # ex.: ("name", "Maria" ↔ "João")
            if decide({**c, field: alt}) != base:
                flips += 1
                break
    return flips / len(cases)
```

Taxas por grupo + razão:

```python
def disparity(rows, group_key, outcome_key):
    by = {}
    for r in rows:
        by.setdefault(r[group_key], []).append(r[outcome_key])
    rates = {g: sum(v) / len(v) for g, v in by.items()}
    hi, lo = max(rates.values()), min(rates.values())
    return rates, (lo / hi if hi else 1.0)
```

Script completo: [`../exemplos/bias_disparity_check.py`](../exemplos/bias_disparity_check.py).

## Checklist

- [ ] Citar 3 fontes de bias e a mitigação de cada
- [ ] Executar teste contrafactual e interpretar
- [ ] Explicar por que remover o atributo não basta (proxies)
- [ ] Dizer quando a amostra é insuficiente para concluir

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 5.5](./55-controles-conformidade.md)
- D4: [4.1 Lacunas de eval](../../04-evaluation-testing-optimization/conteudo/41-lacunas-avaliacao.md) · [4.3 Bias de judge](../../04-evaluation-testing-optimization/conteudo/43-llm-as-judge.md)
- Exemplo: [`../exemplos/bias_disparity_check.py`](../exemplos/bias_disparity_check.py)
