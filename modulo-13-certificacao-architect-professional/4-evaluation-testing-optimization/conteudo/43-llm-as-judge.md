# 4.3 — LLM-as-judge: design e bias

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.3**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Using the Evaluation Tool*, LLM-based grading)

## Objetivo de aprendizado

Quando um judge/rubrica **discorda da revisão humana**, diagnosticar o **bias** (posição, verbosidade, self-preference, judge drift) e **corrigir a rubrica ou o protocolo**, validando contra um conjunto rotulado por humanos.

## O que a prova valida

- Nomear o bias a partir do padrão observado e escolher a mitigação **específica**.
- Saber que judge é um **instrumento** que precisa ser **calibrado** contra humanos e **monitorado** ao longo do tempo.
- Preferir rubrica detalhada + saída discreta + raciocínio antes da nota, em vez de "dê nota 1–10 de qualidade".

## Analogia

Juiz de campeonato: o que sempre dá nota alta a quem se apresenta por último (posição), ao discurso mais longo (verbosidade), ao próprio aluno (self-preference), ou que muda o critério durante o torneio (drift). Treina-se com **rubrica**, **cegamento** e **calibração com juiz sênior**.

## Conceitos-chave

### Os 4 bias

| Bias | Padrão observável | Teste de detecção | Mitigação |
|------|-------------------|-------------------|-----------|
| **Posição** | A resposta "A" vence mais que 50% mesmo trocando a ordem | Rodar cada par em **ambas as ordens**; medir inconsistência | Randomizar/balancear ordem; contar vitória só se consistente nas duas ordens |
| **Verbosidade** | Resposta mais longa ganha mesmo sem ser mais correta | Correlação nota × nº de tokens; versão "inflada" de resposta correta | Rubrica pontua **corretude/completude exigida**, não extensão; penalizar enrolação; normalizar comprimento |
| **Self-preference** | Judge do mesmo modelo/família favorece saídas "do seu estilo" | Comparar scores quando o judge é outro modelo/família; amostra humana cega | Judge de **família/versão diferente** do avaliado; ocultar identidade; calibrar com humanos |
| **Judge drift** | Mesmo caso recebe nota diferente ao longo de semanas/versões do judge | **Casos âncora** (golden) reavaliados periodicamente; acordo com humano cai | Pinar versão do judge; re-calibrar com âncoras a cada mudança; alarme em queda de acordo |

Outros relevantes: **leniência/severidade** (nota sempre alta), **efeito halo** (um aspecto contamina os demais), **viés de formatação** (markdown "parece" melhor).

### Rubrica boa vs ruim

| Ruim | Boa |
|------|-----|
| "Avalie a qualidade geral de 1 a 10" | Critérios separados, cada um com definição e exemplos de ancoragem |
| Julga tudo num único prompt/nota | **Um critério por chamada** (ou campos independentes) |
| Escala longa e subjetiva | Escala **curta e discreta** (correto/incorreto; 0-1-2) |
| Só a nota | **Raciocínio primeiro**, depois veredito (descartar o raciocínio no score) |
| Sem exemplos | 2–3 **exemplos ancorados** por nível |
| Referência ausente | Passa **resposta de referência** / fonte quando existe gabarito |

### Protocolo de calibração

1. Humanos rotulam **N casos** (estratificado por dificuldade e fatia).
2. Rodar o judge → medir **acordo** (ex.: Cohen's κ ou % de acordo) e **matriz de confusão**.
3. Inspecionar **desacordos**: é bias do judge ou rubrica ambígua? Ajustar **rubrica**.
4. Repetir **em set separado** (não calibrar e validar no mesmo conjunto).
5. Em produção: **âncoras** periódicas + amostragem humana contínua + alarme de drift.

### Quando NÃO usar judge

Quando existe verificação determinística (schema válido, SQL executa, teste unitário passa, ID existe). Use **código**.

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Trocar o judge por um modelo maior" | Maior não elimina bias; sem calibração é troca de instrumento sem validar |
| "Pedir ao judge para 'ser imparcial'" | Instrução genérica não corrige bias sistemático |
| "Usar o mesmo modelo avaliado como judge" | Risco de self-preference |
| "Aumentar a escala para 1–100 para mais granularidade" | Piora consistência; escala curta é mais confiável |
| "Média de 3 judges iguais" | Reduz variância, **não** bias sistemático |
| "Eliminar a revisão humana depois do 1º acordo alto" | Drift: precisa de âncoras contínuas |
| Judge discorda dos humanos → "humanos estão errados" | Primeiro verificar ambiguidade da rubrica e consistência entre revisores |

## Exemplo corporativo

**Operadora de telecom — resumos de chamadas.** Judge dá nota maior a resumos longos; humanos preferem os concisos que cobrem os 5 campos obrigatórios.

Diagnóstico: correlação nota × tokens = 0,71 (verbosidade). Rubrica antiga: "o resumo é completo e informativo?".

Correção: rubrica com **checklist de 5 campos** (binário por campo), penalidade por conteúdo irrelevante, comprimento fora da pontuação; judge de família diferente; 150 casos rotulados por 2 humanos (acordo inter-revisor medido); âncoras de 30 casos rodadas semanalmente com alarme se acordo < 0,8.

## Snippets

Rubrica em YAML (ver arquivo completo em [`../exemplos/judge-rubric.yaml`](../exemplos/judge-rubric.yaml)):

```yaml
criterion: required_fields_coverage
scale: {0: "ausente/incorreto", 1: "parcial", 2: "completo e correto"}
instructions: >
  Avalie SOMENTE cobertura dos campos exigidos. Ignore comprimento, tom e formatação.
  Raciocine primeiro em <thinking>; depois responda em <score> com 0, 1 ou 2.
anchors:
  - {score: 2, example: "Cliente: Ana. Motivo: cobrança duplicada. Ação: estorno. Prazo: 5 dias. Sentimento: neutro."}
  - {score: 0, example: "A cliente ligou muito chateada e a conversa foi longa e detalhada."}
```

Teste de posição (ambas as ordens):

```python
def pairwise_consistent(judge, q, a, b):
    r1 = judge(q, first=a, second=b)   # "first" | "second"
    r2 = judge(q, first=b, second=a)
    if (r1 == "first" and r2 == "second"): return "a"
    if (r1 == "second" and r2 == "first"): return "b"
    return "tie_or_position_bias"
```

## Checklist

- [ ] Associar cada bias a um teste de detecção e uma mitigação
- [ ] Escrever rubrica com critério único, escala curta, âncoras e raciocínio antes da nota
- [ ] Descrever calibração com humanos e monitoramento de drift
- [ ] Dizer quando preferir código a judge

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 4.2](./42-evals-processos-negocio.md) · [→ 4.4](./44-design-experimental.md)
- Exemplo: [`../exemplos/judge-rubric.yaml`](../exemplos/judge-rubric.yaml) · [`../exemplos/eval_harness.py`](../exemplos/eval_harness.py)
- Anthropic docs: *Using the Evaluation Tool*, *Reduce hallucinations*, *Increase output consistency*
