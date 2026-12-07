# 6.1 — Compromissos inviáveis em requisitos e SLAs

> **CCAR-P · D6 Stakeholders (7%) · Skill 6.1** — *Unsupportable Commitments in Requirements and SLAs*
> Fonte: Exam Guide v1.1 (7 dez 2026) + docs Anthropic (API, rate limits, prompt caching, Batch, SLAs de nuvem)

## Objetivo

Dado um requisito, contrato ou SLA proposto pelo stakeholder, **identificar o compromisso que a arquitetura Claude não consegue cumprir** e especificar **esclarecimento ou mudança** (reformular métrica, trocar padrão, adicionar controle, renegociar). O item testa julgamento de arquiteto: dizer "não, mas aqui está o que podemos prometer".

Em uma frase: **LLM é probabilístico, dependente de terceiros e com latência variável — SLA determinístico sobre esses atributos é compromisso inviável.**

## Conceitos-chave

### Por que o compromisso é inviável

| Atributo prometido | Por que Claude/arquitetura não sustenta | Reformulação viável |
|--------------------|------------------------------------------|---------------------|
| "100% de acurácia" / "zero alucinação" | Saída é amostrada; mesmo com `temperature=0` não há garantia formal de correção | Taxa-alvo medida em eval (ex.: ≥ 95% groundedness no golden set) + gate HITL/validador determinístico nos casos de alto risco |
| "Respostas idênticas sempre" (determinismo) | Não há garantia de saída bit-a-bit; modelos são atualizados/depreciados | Schema estruturado + validação; testes de regressão; model pin por snapshot |
| "p99 < 2 s" para fluxo agentic com N tool calls | Latência = soma de rounds (TTFT + geração + tools); cauda é dominada por retry/rate limit | SLO por etapa; streaming; tier menor; cache; SLA assíncrono para tarefas longas |
| "99,99% de disponibilidade" ponta a ponta | Disponibilidade composta = produto das dependências (API/nuvem × tools × retrieval × rede) | SLO ≤ menor dependência crítica; fallback routing; degradação graciosa |
| "Sem limite de volume / sem throttling" | Rate limits (RPM/ITPM/OTPM), quotas por tier e capacidade regional existem | Capacity plan, limites contratuais, fila, Batch para cargas não interativas |
| "Dados nunca saem do país" sobre superfície errada | Residência depende da **superfície** (API direta vs Bedrock/Vertex/Foundry) e da região | Escolher superfície com atestação; documentar escopo da garantia (inputs vs logs vs backups) |
| "Zero retenção = residência" | ZDR cobre **retenção**, não **local de processamento** | Tratar como duas obrigações distintas |
| "Modelo X para sempre" | Modelos têm ciclo de depreciação | Cláusula de migração + re-baseline de evals (ver D4.7) |
| "Sempre cumpre política Y" só no prompt | Prompt é guidance, não enforcement | Controle determinístico (hook, validação, permissão) |
| "Agente autônomo sem aprovação humana" em ação irreversível | Falha de risco inaceitável (D5.4) | Gate HITL apenas no ponto irreversível |
| "Custo fixo mensal" com tokens variáveis | Custo escala com tokens in/out, cache hit, tier | Teto por request/tenant, budget alerts, cache, roteamento por tier |

### Restrição dura vs preferência

A prova explora o conflito requisito × arquitetura. Classifique cada linha do SLA:

1. **Restrição dura** (regulatória, contratual, irreversível) → a arquitetura se curva a ela.
2. **Meta mensurável** (SLO) → precisa de métrica, janela, método de medição e responsável.
3. **Preferência** (UX, hosting, "queremos o mais novo") → negociável.

O compromisso é **inviável** quando (a) promete garantia determinística de componente probabilístico, (b) exige disponibilidade superior à da dependência mais fraca, ou (c) não define métrica/medição (não auditável).

### Anatomia de um SLA defensável

| Elemento | Pergunta de arquiteto | Exemplo ruim | Exemplo bom |
|----------|-----------------------|--------------|-------------|
| Métrica | O que exatamente é medido? | "Alta qualidade" | "Groundedness ≥ 95% em golden set de 400 casos, juiz calibrado" |
| Escopo | Qual caminho/estágio? | "O sistema responde rápido" | "TTFT p95 < 1,5 s no endpoint de chat; excluído: tarefas de análise > 60 s" |
| Janela | Mensal? por request? | "Sempre" | "Mensal, excluindo manutenção programada" |
| Dependências | O que está fora do controle? | omitido | "Excluídas indisponibilidades do provedor de modelo; crédito conforme SLA upstream" |
| Remédio | O que acontece em violação? | "Multa total" | "Crédito de serviço escalonado + RCA em 5 dias úteis" |
| Medição | Quem mede e com qual telemetria? | implícito | "OTel traces + dashboard acordado" |

### Disponibilidade composta (conta que o arquiteto deve saber)

\[
A_{total} = \prod_i A_i
\]

Ex.: API de modelo 99,9% × retrieval 99,9% × tool de CRM 99,5% × gateway 99,95% ≈ **99,25%**. Prometer 99,9% ponta a ponta sem redundância é inviável. Fallback routing (outro tier/região/superfície) ou modo degradado (resposta sem tool) eleva a disponibilidade **percebida**, mas deve estar escrito no SLA como "degradado conta como disponível?".

### Latência: o que realmente dominam

- **TTFT** depende do tamanho do input (prefill), cache hit e carga.
- **Tempo total** = TTFT + (tokens de saída × tempo/token) + tool calls + rounds do loop.
- Cauda (p99) é dominada por retries, rate limit 429, cold caches e tools lentas — **não** controlável por prompt.
- Alavancas reais: tier menor, menos output (limitar `max_tokens`), streaming, cache, paralelizar tools, retrieval mais raso. Cada uma tem custo em outra dimensão (ver D3.3).

## Armadilhas de prova

| Armadilha | Como identificar | Resposta correta |
|-----------|------------------|------------------|
| Aceitar "99,9%" sem olhar a cadeia | Várias dependências em série | Calcular composta; renegociar SLO ou adicionar redundância |
| "Corrigir" no prompt um SLA determinístico | Opção diz "instruir o modelo a nunca errar" | Controle arquitetural + métrica estatística |
| Confundir ZDR com residência | Requisito cita "dados no país" | Superfície/região é o decisor; ZDR é retenção |
| Prometer latência sem separar caminhos | Fluxo agentic multi-tool | SLO por classe de requisição; assíncrono para longas |
| Resolver só "mais capacidade" | Falha é ausência de métrica/medição | Esclarecer a métrica antes de escalar |
| Cortar o requisito inteiro | Opção "recusar o projeto" | Preferir **reformular** mantendo o objetivo de negócio |
| Distractor "aumentar temperature=0 para garantir" | Pede determinismo | Reduz variância, **não** garante |

## Exemplo corporativo

Banco digital propõe no contrato com cliente PJ: *"Assistente de conciliação responde em até 3 s, 100% das vezes correto, disponível 99,99%, usando o modelo mais recente sempre."*

Diagnóstico (formato de resposta de prova):

1. **100% correto** → inviável; substituir por "≥ 97% de conciliações corretas no golden set; divergências > R$ 10 mil passam por revisão humana".
2. **3 s sempre** → fluxo faz 4 tool calls; p95 realista 6–9 s; propor SLO p95 por etapa + streaming + confirmação assíncrona > 15 s.
3. **99,99%** → cadeia API × ERP × banco de dados limita a ~99,5%; propor 99,5% com modo degradado (consulta sem sugestão automática).
4. **Modelo mais recente sempre** → conflita com validação regulatória; propor *pin* + janela de migração com re-baseline de evals.

Rascunho completo em [`../exemplos/sla-negociacao-memo.md`](../exemplos/sla-negociacao-memo.md). Verificador de composição: [`../exemplos/sla_composta.py`](../exemplos/sla_composta.py).

## Snippet: cláusula SLO reescrita (YAML)

```yaml
slo:
  service: conciliacao-assistente
  window: monthly
  objectives:
    - id: quality
      metric: groundedness_score
      target: ">= 0.97"
      method: "golden set 400 casos, juiz calibrado (kappa >= 0.7), rodado a cada release"
      escalation: "divergencia > R$10.000 => revisao humana obrigatoria"
    - id: latency
      metric: ttft_p95_ms
      target: "<= 1500"
      scope: "endpoint /chat; exclui tarefas assincronas"
    - id: availability
      target: ">= 99.5%"
      degraded_mode_counts_as_available: true   # sem sugestao automatica, apenas consulta
  exclusions:
    - "indisponibilidade comprovada do provedor de modelo (credito conforme SLA upstream)"
    - "janela de manutencao comunicada com 5 dias uteis"
  model_policy: "pin de snapshot; migracao com 30 dias e re-baseline de evals"
```

## Checklist

- [ ] Explicar em 2 frases por que "100% correto" é inviável e qual a reformulação
- [ ] Calcular disponibilidade composta de uma cadeia de 4 dependências
- [ ] Separar restrição dura / SLO / preferência em um contrato real
- [ ] Citar 3 armadilhas (ZDR≠residência, prompt≠enforcement, SLA sem métrica)
- [ ] Resolver 1 cenário no estilo amostra do guia: identificar o compromisso + especificar o esclarecimento

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [62 ADR](./62-architecture-decision-records.md) · [63 Handoff](./63-handoff-operacional.md)
- D3.3 restrição de desempenho · D3.8 confiabilidade · D1.6 superfície/runtime · D5.5 compliance
- Guia PT: [Exam Guide v1.1](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
