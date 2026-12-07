# Questões amostra do Exam Guide v1.1 — análise com racional

> Itens ilustrativos do guia (não fazem parte do banco ao vivo). Texto completo e gabarito: guia PT, Seção 7. Aqui: **como pensar**.
> Gabaritos: **A / B / B**.

## Protocolo de resolução (aplique em todas)

1. **Pergunta**: o que pede? ("qual restrição decide + qual trade-off", "qual mudança resolve", "qual revisão mantém risco aceitável e remove atraso").
2. **Restrições duras** no cenário (residência, irreversibilidade, side effect).
3. **Mecanismo de falha** (onde exatamente quebra?).
4. **Menor mudança** que resolve sem reintroduzir o problema.
5. Eliminar alternativas pelo **motivo** de cada falha (anote-o).

---

## Amostra 1 · D1 Solution Design — Resposta **A**

**Cenário:** assistente de contratos em firma financeira. Jurídico: documentos e **todas as entradas do modelo** dentro do perímetro da nuvem da firma (atestações de residência). Produto: features novas o quanto antes. Plataforma: Anthropic hospede o loop do agente.

**Habilidade (D1.6):** selecionar superfície/runtime sob residência, conformidade, ownership operacional.

| Opção | Veredito | Racional |
|-------|----------|----------|
| **A** — Marketplace da nuvem da firma; residência vinculante; aceita lag de features e ownership do runtime/estado | ✔ | Residência atestada = restrição **dura**; marketplace mantém inputs no perímetro. Trade-offs reais: features chegam depois e a firma opera loop/estado de sessão |
| B — Anthropic API + runtime hospedado; ZDR resolve | ✘ | **ZDR trata retenção, não local de processamento** |
| C — Anthropic API + espelhar documentos | ✘ | Espelhar não muda para onde **os inputs do modelo** vão |
| D — Marketplace + runtime hospedado, sem trade-off | ✘ | Premissa falsa: nem toda superfície oferece runtime hospedado; "sem trade-off" é sinal de alerta |

**Padrão a memorizar:** restrição dura → superfície; preferência (features, hosting) → paga o custo (trade-off explícito).
**Técnica:** desconfie de alternativas que dizem "sem trade-off" ou que resolvem conformidade com um recurso de outro eixo (ZDR).
**Ponte D6:** este é exatamente o conteúdo que um ADR deve registrar (ver [`ADR-0007`](../../06-stakeholder-lifecycle/exemplos/adr-0007-superficie-assistente-contratos.md)).

---

## Amostra 2 · D3 Integration — Resposta **B**

**Cenário:** pico → muitos 429 → wrapper faz retry com backoff exponencial → dia seguinte, **reembolsos duplicados**. Traces: duplicatas = requests que deram **timeout no client depois** de a tool já ter executado.

**Habilidade (D3.8):** controle de confiabilidade para tools com side effect, sem efeitos duplicados.

| Opção | Veredito | Racional |
|-------|----------|----------|
| A — Aumentar timeout, reduzir retries | ✘ | Reduz a **frequência** da corrida; não elimina (retry ainda reexecuta) |
| **B** — **Idempotency key** por chamada de pagamento | ✔ | Retry vira seguro: a tool devolve o resultado original; corrige a causa (reexecução de side effect) |
| C — Batch em picos | ✘ | Batch é assíncrono/não interativo; reembolso síncrono com side effect não cabe; não elimina duplicidade |
| D — Instruir no prompt a checar pagamento existente | ✘ | Retry acontece **no wrapper**, onde o modelo não vê o resultado anterior; prompt ≠ enforcement |

**Padrão:** *retry + side effect ⇒ idempotency key.* Backoff trata a causa do 429, não da duplicidade.
**Técnica:** use os **traces** do cenário — "timeout depois da execução" é a pista do mecanismo.
**Ponte D6:** em handoff, a idempotência entra no runbook de 429 (ver [`runbook-429-rate-limit.md`](../../06-stakeholder-lifecycle/exemplos/runbook-429-rate-limit.md)).

---

## Amostra 3 · D5 Governance — Resposta **B**

**Cenário:** agente de operações de conta em 6 passos: ler pedido, buscar conta, rascunhar plano, atualizar contatos, **mudar plano de cobrança (cobrança pró-rata imediata)**, enviar e-mail. Gate humano antes de **cada** tool call → aprovações acumulam, pedidos esperam horas.

**Habilidade (D5.4):** definir onde gates humanos pausam ações irreversíveis/high-stakes sem travar caminhos de risco aceitável.

| Opção | Veredito | Racional |
|-------|----------|----------|
| A — Remover todos os gates; review pós-execução | ✘ | Review pós **não impede** a cobrança irreversível |
| **B** — Gate **só** na mudança de billing; demais sem aprovação; e-mail restrito ao endereço cadastrado; audit log para reverter contato | ✔ | Reversibilidade/stakes decidem. Ler/buscar sem side effect; contato é reversível/auditável; e-mail contido por controle **determinístico**; billing = efeito financeiro imediato |
| C — Gate só no plano | ✘ | Atrasa tudo ainda assim e a execução pode **divergir** do plano aprovado |
| D — Confidence threshold | ✘ | Confiança do modelo não é controle confiável para ação irreversível |

**Padrão:** *HITL na ação irreversível + controle determinístico nas demais.*
**Técnica:** classifique cada passo como (sem side effect / reversível / irreversível) antes de olhar as opções.

---

## Meta-padrões das 3 amostras

| Meta-padrão | Aparece em |
|-------------|------------|
| Restrição dura > preferência | A1 |
| Causa do mecanismo, não do sintoma | A2 |
| Controle proporcional ao stakes | A3 |
| "Prompt/threshold/ZDR" como falso controle | A1 (ZDR), A2 (prompt), A3 (confidence) |
| A resposta correta é **específica** e **mínima** | A2, A3 |

## Exercícios de transferência (D6/D7, originais)

**T1 (D6.1).** Contrato exige "100% de respostas corretas e 99,99% de disponibilidade". **Resposta-modelo:** inviável (probabilístico; disponibilidade composta limitada pela dependência mais fraca) → SLO estatístico medido em eval + gate humano em alto risco + disponibilidade com modo degradado. Ver [`sla-negociacao-memo.md`](../../06-stakeholder-lifecycle/exemplos/sla-negociacao-memo.md).

**T2 (D6.2).** ADR "usar Anthropic API por velocidade" ignora residência. **Revisão:** restrição R1, alternativas reais, trade-offs aceitos, risco residual com dono/gatilho.

**T3 (D7.2).** Job de CI trava aguardando permissão. **Resposta-modelo:** `dontAsk` + allowlist + `--max-turns` + runner isolado (não `bypassPermissions`).

**T4 (D7.3).** PRs do agente mesclados após CI verde sem humano. **Resposta-modelo:** branch protection com aprovação humana + CODEOWNERS (T2 com 2 aprovações) + agente sem permissão de merge + atestação do autor.
