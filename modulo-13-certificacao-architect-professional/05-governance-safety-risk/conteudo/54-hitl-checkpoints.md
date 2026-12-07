# 5.4 — Checkpoints human-in-the-loop

> **CCAR-P · D5 Governance, Safety, and Risk Management · 5.4**
> Fonte: Exam Guide v1.1 (**Amostra 3**) + docs Anthropic (Agent SDK permissions/hooks, Claude Code permissions)

## Objetivo de aprendizado

Definir **onde** gates humanos devem **pausar** ações **irreversíveis ou de alto stake**, sem travar os caminhos de risco aceitável — usando **reversibilidade** e **stakes** como critério, não "confiança do modelo" nem "todo tool call".

## O que a prova valida

- Gate **pré-execução** apenas onde a ação é **irreversível/alto impacto** e **não há controle determinístico** suficiente.
- Passos de leitura/consulta e ações **reversíveis e auditáveis** seguem sem aprovação.
- **Review pós-execução** não substitui gate para ação irreversível.
- **Confidence threshold** do modelo **não** é controle confiável.
- Reduzir gates com **controles determinísticos** (ex.: restringir e-mail ao endereço cadastrado).

## Analogia

Banco: consultar saldo é automático; transferir R$ 50 é automático com autenticação; transferir R$ 500 mil exige gerente. Se o gerente tivesse de aprovar até a consulta de saldo, a agência pararia — e os gerentes aprovariam sem ler.

## Amostra 3 do guia (caso-âncora)

Agente de operações com 6 passos; gate humano **antes de cada tool call**; fila de aprovação acumula por horas.

| # | Passo | Efeito | Reversível? | Gate? | Controle alternativo |
|---|-------|--------|-------------|-------|----------------------|
| 1 | Ler pedido | Nenhum | — | Não | Read-only |
| 2 | Buscar conta | Nenhum | — | Não | Read-only |
| 3 | Rascunhar plano | Nenhum (artefato interno) | Sim | Não | — |
| 4 | Atualizar contatos | Dado mutável | **Sim** (audit log) | Não | Reversão via audit log |
| 5 | **Mudar plano de cobrança** | **Cobrança pró-rata imediata** | **Não pelo agente** | **SIM** | Aprovação pré-execução |
| 6 | Enviar e-mail de confirmação | Comunicação | Parcialmente | Não | **Restringir ao endereço já cadastrado** |

**Resposta B**: gate **somente** no passo 5; demais sem aprovação; e-mail restrito ao endereço cadastrado; audit log para reverter update incorreto de contato.

Por que as outras erram:

| Opção | Erro |
|-------|------|
| A — Remover todos os gates + review pós | Review pós **não impede** a cobrança |
| C — Gate só no plano (rascunho) | Atrasa tudo; execução pode **divergir** do plano aprovado |
| D — Limiar de confiança do modelo | Não é controle confiável para ação irreversível |

## Conceitos-chave

### Critério de gate

| Pergunta | Se SIM → |
|----------|----------|
| A ação tem **efeito externo irreversível** (dinheiro, deleção, envio a terceiros, deploy prod)? | Gate pré-execução |
| O custo de erro é **alto** (legal, financeiro, segurança)? | Gate ou limite determinístico |
| Existe **controle determinístico** que reduz o risco ao aceitável (allowlist, limite de valor)? | Aplicar controle; gate talvez dispensável |
| É **reversível** e **auditável** com baixo custo? | Sem gate; audit log + rollback |
| Só **lê** ou **rascunha**? | Sem gate |

### Tipos de checkpoint

| Tipo | Quando | Observação |
|------|--------|------------|
| **Aprovação pré-execução** | Irreversível/alto stake | Humano vê **a ação exata** (args), não só o plano |
| **Limite determinístico + escalonamento** | Valor ≤ limiar auto; > limiar HITL | Ex.: reembolso > R$ 100 |
| **Review amostral pós** | Baixo risco, reversível | Detecta drift/abuso; **não** previne |
| **Break-glass** | Emergência | Registro reforçado |

### O que o humano vê (para aprovar de fato)

- A **ação exata** a executar (tool + argumentos), não um resumo vago.
- **Contexto mínimo**: quem pediu, por quê, impacto ($ / registros).
- **Evidência** (fontes consultadas) e **alternativas**.
- Opções: aprovar / rejeitar / editar; **timeout seguro** (rejeita por padrão).
- Vincular aprovação ao **hash/ID da ação**: a execução só roda se os args coincidirem com o aprovado.

### Anti-padrões

| Anti-padrão | Efeito |
|-------------|--------|
| Gate em **todo** tool call | Fila, fadiga de aprovação, "aprovar sem ler" → falsa segurança |
| Gate **só no plano** | Execução diverge; humano aprovou algo diferente |
| Gate por **confiança do modelo** | Score mal calibrado; atacante controla a "confiança" |
| Gate por **sentimento** do usuário | Emoção ≠ risco |
| Aprovação **sem args** | Humano aprova abstração |
| Sem **timeout/default seguro** | Itens pendentes viram execução tácita |

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Remover todos os gates; confiar no audit log" | Cobrança irreversível já ocorreu |
| "Manter gate em todos os passos por segurança" | Atraso desnecessário; gates fora do irreversível |
| "Gate no plano em vez da execução" | Divergência plano→execução |
| "Aprovar só quando o agente reportar baixa confiança" | Confiança auto-relatada não é controle |
| "Gate em leitura de dados sensíveis" | Resolver com permissões/ACL, não com humano em cada leitura |
| "Review pós-execução como equivalente a gate" | Prevenção ≠ detecção |

## Exemplo corporativo

**Telecom — agente de operações de contas.** Antes: gate em 6 passos, SLA estourado. Depois:

- Gate **somente** em `change_billing_plan` (cobrança pró-rata imediata).
- `send_confirmation_email` com destinatário **travado** no e-mail cadastrado do titular.
- `update_contacts` sem gate; **audit log** com valor anterior para reversão.
- Fila de aprovação com SLA de 15 min, timeout → rejeita e notifica.
- Métrica: tempo médio de pedido ↓ de horas para minutos; **0** cobranças indevidas no trimestre.

## Snippets

Política declarativa:

```yaml
hitl_policy:
  default: auto
  gates:
    - tool: change_billing_plan
      reason: "cobrança pró-rata imediata (irreversível pelo agente)"
      approver_role: billing_ops
      show: [account_id, old_plan, new_plan, prorated_amount, requester]
      timeout_s: 900
      on_timeout: reject
  deterministic_controls:
    - tool: send_confirmation_email
      constraint: "to == account.registered_email"
    - tool: update_contacts
      constraint: "audit_log.before_value=true"
  never_gate_on: [model_confidence, sentiment, every_tool_call]
```

Gate vinculado ao hash da ação:

```python
def execute_gated(action, approvals):
    h = action_hash(action.tool, action.args)
    ap = approvals.get(h)
    if not ap or ap.status != "approved" or ap.expired():
        return pause_for_approval(action, h)   # humano vê a AÇÃO EXATA
    return run_tool(action)                    # args idênticos aos aprovados
```

Fluxo executável: [`../exemplos/hitl_gate_workflow.py`](../exemplos/hitl_gate_workflow.py) · política: [`../exemplos/hitl-policy.yaml`](../exemplos/hitl-policy.yaml).

## Checklist

- [ ] Classificar os 6 passos da Amostra 3 (gate / sem gate / controle determinístico)
- [ ] Justificar por que A, C e D estão errados
- [ ] Listar o que o humano precisa ver para aprovar de verdade
- [ ] Explicar fadiga de aprovação e como evitá-la

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 5.3](./53-avaliacao-riscos.md) · [→ 5.5](./55-controles-conformidade.md)
- D1: [1.1 Delegação Claude × humanos](../../01-solution-design-architecture/conteudo/11-delegacao-claude-humanos.md)
- Foundations: [1.4 Workflow enforcement e HITL](../../../modulo-12-certificacao-architect-foundations/1-agentic-architecture-orchestration/conteudo/14-workflow-enforcement-hitl.md)
- Exemplo: [`../exemplos/hitl_gate_workflow.py`](../exemplos/hitl_gate_workflow.py)
