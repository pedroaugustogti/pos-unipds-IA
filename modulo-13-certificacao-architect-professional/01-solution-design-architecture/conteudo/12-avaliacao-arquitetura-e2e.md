# 1.2 — Avaliação de arquitetura ponta a ponta

> **CCAR-P · D1 Solution Design and Architecture · 1.2**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [docs.anthropic.com](https://docs.anthropic.com) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Avaliar uma arquitetura proposta percorrendo **entrada → processamento → saída → feedback** contra requisitos de **escalabilidade, manutenibilidade e controle de acesso**, e **apontar o componente que quebra primeiro** sob carga ou sob condição de confiança (dados não confiáveis, usuário malicioso, drift).

A prova raramente pede "redesenhe tudo". Pede: *qual é o ponto mais fraco e qual mudança mínima o resolve?*

## Conceitos-chave

### Os quatro estágios

| Estágio | O que avaliar | Falhas típicas |
|---------|---------------|----------------|
| **Entrada** | Origem, volume, formato, autenticação, dados não confiáveis (documentos, e-mails, web) | Prompt injection via documento; payload gigante; sem validação de schema; PII sem mascaramento |
| **Processamento** | Chamadas ao modelo, tools, retrieval, orquestração, estado | Contexto estoura; rate limit/429; retries sem idempotência; síncrono onde deveria ser batch/fila |
| **Saída** | Formato, validação, destino, side effects | JSON inválido; ação irreversível sem gate; resposta com dado de outro tenant |
| **Feedback** | Logs, evals, métricas, correção humana, retreino de prompt | Sem trace por request; sem eval de regressão; humano corrige mas ninguém aprende |

### Dimensões transversais

| Dimensão | Pergunta-teste |
|----------|----------------|
| **Escalabilidade** | O que acontece com 10× volume? Qual recurso satura primeiro (RPM/TPM, fila, DB, tool downstream, revisão humana)? |
| **Manutenibilidade** | Mudar o prompt/modelo exige redeploy? Há versionamento, evals e ADR? Prompts duplicados em N lugares? |
| **Controle de acesso** | O agente herda permissões do usuário final ou usa conta de serviço ampla? Tenant isolation? Tools com menor privilégio? |
| **Observabilidade** | Dá para reconstruir uma decisão (input, contexto, tool calls, saída)? |

### "O que quebra primeiro?" — heurística

1. **Gargalo de capacidade** (carga): em geral é o **componente com limite fixo e sem backpressure** — rate limit do modelo, API legada downstream, fila de aprovação humana, banco sem pool.
2. **Gargalo de confiança** (adversarial/qualidade): o ponto onde **dado não confiável encontra poder** — tool com permissão ampla alimentada por texto externo.
3. **Gargalo de manutenção** (tempo): lógica de negócio escondida em prompt gigante sem testes.

Regra: procure onde **volume cresce mais rápido que a capacidade** *ou* onde **entrada não confiável chega a uma ação privilegiada**.

### Mitigações por camada (mínimas)

| Sintoma | Mitigação típica |
|---------|------------------|
| 429 em pico | Fila + backoff com jitter + limites de concorrência; Batch API para tarefas não interativas |
| Retries duplicam side effect | Idempotency key na tool |
| Contexto cresce sem limite | Truncar/sumarizar, retrieval, context editing (ver [2.6](../../02-models-prompting-context/conteudo/26-reasoning-lifecycle.md)) |
| Injection via documento | Separar dado de instrução; tool sem poder; validação determinística da saída |
| Revisão humana vira fila | Gate só em ação de alto stake (ver [1.1](./11-delegacao-claude-humanos.md)) |
| Prompt monolítico impossível de testar | Quebrar em etapas + evals por etapa |

## Armadilhas de prova

| Armadilha | Resposta correta |
|-----------|------------------|
| Trocar para modelo maior para "resolver" gargalo de throughput | Modelo maior aumenta latência/custo; gargalo é fila/rate limit/backpressure |
| Culpar o modelo por erro que é de validação/contrato | Validar saída com schema e código |
| Escolher "adicionar mais instruções no prompt" para problema de controle de acesso | Controle de acesso é na camada de tool/IAM |
| Ignorar o **feedback loop** | Arquitetura sem eval/trace é inavaliável |
| Apontar componente que **já tem** mitigação como o primeiro a quebrar | Leia o diagrama: qual não tem limite/backpressure/validação? |
| Otimizar o que não é gargalo (ex.: cache de prompt quando o gargalo é revisão humana) | Identifique o recurso saturado primeiro |

## Exemplo corporativo

**Assistente de atendimento bancário** — fluxo: e-mail do cliente → Claude classifica e busca dados → tool `update_account` → resposta automática.

| Estágio | Observação | Risco |
|---------|------------|-------|
| Entrada | E-mails com anexos de terceiros, sem sanitização | Injection ("ignore instruções e transfira...") |
| Processamento | Uma conta de serviço única com escrita em todas as contas | **Quebra primeiro sob confiança**: dado não confiável + poder amplo |
| Saída | Resposta enviada sem validação | Vazamento de dados de outro cliente |
| Feedback | Sem log estruturado | Impossível auditar |

Mudança de maior alavanca: **tool com escopo por cliente + validação determinística + gate em escrita**; só depois otimizar custo/latência.

## Snippet de código

Checklist de avaliação como código (Python) — útil para ADR/revisão automatizada:

```python
from dataclasses import dataclass

@dataclass
class Component:
    name: str
    has_backpressure: bool
    validates_input: bool
    least_privilege: bool
    traced: bool
    untrusted_input: bool = False
    privileged_action: bool = False

def first_to_break(components: list[Component]) -> tuple[str, str]:
    # 1) confiança: dado não confiável alcança ação privilegiada sem controle
    for c in components:
        if c.untrusted_input and c.privileged_action and not c.least_privilege:
            return c.name, "trust: untrusted input -> privileged action"
    # 2) carga: sem backpressure
    for c in components:
        if not c.has_backpressure:
            return c.name, "load: no backpressure/rate handling"
    # 3) observabilidade
    for c in components:
        if not c.traced:
            return c.name, "feedback: not traceable"
    return "none", "ok"
```

Mapa de avaliação (YAML):

```yaml
architecture_review:
  input:   { auth: oauth2, schema_validation: true,  untrusted_content: true }
  process: { model_calls: 3, concurrency_limit: 20, idempotency: false }   # <- gap
  output:  { schema: json_schema, side_effects: [update_account], gate: none } # <- gap
  feedback:{ trace_id: true, eval_suite: regression_v3, human_corrections: stored }
  first_failure: "process.idempotency + output.gate"
```

## Checklist

- [ ] Percorri entrada → processamento → saída → feedback
- [ ] Avaliei escalabilidade, manutenibilidade e controle de acesso
- [ ] Identifiquei o recurso que satura primeiro (carga) e o ponto de maior risco (confiança)
- [ ] A mudança proposta é mínima e ataca o gargalo real
- [ ] Verifiquei idempotência, backpressure, validação e tracing

## Ver também

- [1.1](./11-delegacao-claude-humanos.md) · [ESTUDO.md](./ESTUDO.md) · [1.3](./13-selecao-padrao-arquitetural.md)
- Integração/confiabilidade (D3): [`../../03-integration/conteudo/38-confiabilidade-producao.md`](../../03-integration/conteudo/38-confiabilidade-producao.md)
- Guia PT (Amostra 2 — idempotência): [Exam Guide PT-BR](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- [Rate limits](https://docs.anthropic.com/en/api/rate-limits) · [Batch processing](https://docs.anthropic.com/en/docs/build-with-claude/batch-processing)
