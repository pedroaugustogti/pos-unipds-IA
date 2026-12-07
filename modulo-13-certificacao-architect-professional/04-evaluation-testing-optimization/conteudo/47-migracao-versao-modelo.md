# 4.7 — Migração de versão de modelo

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.7**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Model deprecations*, *Models overview*, *Migrating*)

## Objetivo de aprendizado

Avaliar **readiness** de migração (cronograma de **depreciação** + **regressões** medidas) e escolher a resposta: **pin**, **retune de prompts**, **re-baseline de evals** ou **adiar**.

## O que a prova valida

- Migração é **decisão com evidência** (evals), não "usar sempre o mais novo".
- Depreciação tem **data de aposentadoria**: adiar é válido só **dentro da janela**.
- Novo modelo muda comportamento: prompts calibrados para o antigo podem **regredir**; baselines antigas deixam de valer → **re-baseline**.
- **Pin** de versão evita mudança silenciosa; **alias** "latest" pode mudar sob você.

## Analogia

Atualizar o sistema operacional de uma frota de caixas: testa num piloto, mede, ajusta drivers (prompts), define nova linha de base — e respeita a data em que o suporte do SO antigo acaba.

## Conceitos-chave

### As 4 respostas

| Resposta | Quando | Ação |
|----------|--------|------|
| **Pin** | Hoje funciona; precisa de estabilidade; ainda há janela até aposentadoria | Fixar **snapshot/ID datado**; não usar alias móvel; agendar migração antes da data |
| **Retune** | Regressão localizada, causa em prompt/formatação (instruções literais, verbosidade, formato) | Ajustar prompts/few-shots no **set de tuning**; revalidar no **holdout** |
| **Re-baseline** | Novo modelo muda distribuição de saída/custo/latência; métricas antigas não comparáveis | Rerrodar suite completa no novo modelo; definir **novo baseline** e novos limiares |
| **Adiar** | Regressão em critério duro (safety/segurança/qualidade) sem fix viável **e** ainda há janela | Manter pin, registrar risco e **data-limite**; plano de contingência (tier alternativo/fornecedor/superfície) |

### Matriz de decisão

| Sinal | Resposta típica |
|-------|-----------------|
| Evals ok, custo/latência ok, data de retirada próxima | Migrar (promover gradualmente) |
| Pequena regressão em formato/estilo | Retune → revalidar |
| Regressão ampla + baselines antigas obsoletas | Re-baseline + retune |
| Regressão em safety/segurança crítico, janela longa | Adiar com pin + plano |
| Janela quase no fim e regressão persiste | **Não dá para adiar**: mitigar (retune intensivo, gates extras, humano no loop) |
| Sem evals de regressão | Primeiro **construir evals** (4.1/4.2); sem elas migrar é aposta |

### Pipeline de migração

1. **Inventário**: onde cada modelo/versão é usado (IDs em config, não hardcoded).
2. **Calendário**: data de depreciação/retirada (docs oficiais) → data-limite interna (com folga).
3. **Rodar suite** no modelo candidato: tune → ajustes → **holdout** + fatias + safety/security + custo/latência.
4. **Comparar** com baseline pareado ([4.4](./44-design-experimental.md)).
5. **Rollout progressivo**: shadow → canary (%) → rampa; **rollback** = voltar o pin.
6. **Re-baseline** e atualizar limiares/SLOs/orçamentos de custo (tokenizer e verbosidade mudam custo/tarefa).
7. Atualizar ADR, runbook e monitoramento (alarme por versão).

### Pontos de regressão frequentes

| Área | O que checar |
|------|--------------|
| Seguir instruções | Interpretação mais literal/menos literal; formato de saída |
| Verbosidade/estilo | Tamanho de resposta → custo, truncamento, parsers |
| Tool use | Escolha de tool, paralelismo, args |
| Custo | Tokens/tarefa (tokenizer), preço do tier |
| Latência | TTFT, throughput, turnos |
| Parâmetros | Parâmetros suportados/removidos entre versões |
| Safety/segurança | Taxas de recusa e resistência a injeção |
| Cache | Mudança de modelo invalida cache → custo temporário |

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Apontar para alias `latest` para sempre ficar atualizado" | Mudança silenciosa; sem controle de regressão |
| "Migrar direto, o modelo novo é melhor" | Sem evidência; regressões em seu caso de uso |
| "Manter baseline antigo de métricas" | Não comparável; precisa re-baseline |
| "Adiar indefinidamente" | Há data de aposentadoria; vira incidente |
| "Retune sem holdout" | Overfit; regressão escondida |
| "Retune quando a regressão é de safety crítico e janela longa" | Pode ser adiar/pin com plano; avaliar severidade |
| Ignorar custo/latência na migração | Preço/tokenizer/verbosidade podem estourar orçamento |

## Exemplo corporativo

**E-commerce — classificador de devoluções em produção com modelo X (aposentadoria em 5 meses).**

- Suite no modelo candidato: acurácia 96,1% (baseline 95,8%), mas `parse_error` 4% — novo modelo adiciona texto antes do JSON.
- Ação: **retune** (prefill/instrução de formato + structured output), revalida no holdout → `parse_error` 0,1%.
- Custo/tarefa +18% (mais verboso) → **re-baseline** de orçamento e limites de `max_tokens`.
- Rollout: shadow 1 semana → canary 10% → 100%; **pin** do ID do novo modelo; alarme por `model_id`.
- Se o safety tivesse regredido sem fix: **adiar** com pin até 6 semanas antes da retirada, com plano B.

## Snippets

```yaml
# model-migration-plan.yaml (resumo; completo em ../exemplos/)
current: {model: "<snapshot-datado-atual>", retirement_date: "2027-04-30"}
candidate: {model: "<snapshot-datado-candidato>"}
internal_deadline: "2027-03-15"
gates:
  quality_vs_baseline_pp: ">= -1.0"
  safety_violation_rate: "<= baseline"
  injection_block_rate: "== 1.0"
  cost_per_task: "<= 1.25x baseline"
  p95_seconds: "<= 15"
rollout: [shadow_7d, canary_10pct_3d, ramp_50, full]
rollback: "repin current model id"
```

```python
MODELS = {  # IDs em config versionada, nunca espalhados no código
    "classifier": os.environ["CLASSIFIER_MODEL_ID"],   # pin: snapshot datado
}
```

Completo: [`../exemplos/model-migration-plan.yaml`](../exemplos/model-migration-plan.yaml).

## Checklist

- [ ] Citar as 4 respostas (pin / retune / re-baseline / adiar) e quando cada uma
- [ ] Explicar por que alias móvel é risco
- [ ] Listar 5 áreas de regressão a testar
- [ ] Montar rollout com rollback = repin

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 4.6](./46-custo-latencia.md)
- D2: [2.1 Seleção de tier](../../02-models-prompting-context/conteudo/21-selecao-tier-modelo.md)
- D6: [6.3 Handoff operacional](../../06-stakeholder-lifecycle/conteudo/63-handoff-operacional.md)
- Anthropic docs: *Model deprecations*, *Models overview*
