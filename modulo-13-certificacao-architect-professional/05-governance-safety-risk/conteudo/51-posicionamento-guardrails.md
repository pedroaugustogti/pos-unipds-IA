# 5.1 — Posicionamento de guardrails

> **CCAR-P · D5 Governance, Safety, and Risk Management · 5.1**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Mitigate jailbreaks and prompt injections*, *Reduce prompt leak*, *Handle tool calls*)

## Objetivo de aprendizado

Dado um **caminho de misuse** (como o abuso realmente acontece), escolher o **ponto** e o **tipo** de guardrail que **fecha esse caminho** sem **degradar o uso legítimo**.

## O que a prova valida

- Guardrail vale **onde o caminho de abuso passa**, não onde é conveniente.
- **Determinístico** (código, schema, allowlist, permissões) > **probabilístico** (instrução no prompt, classificador) para ações de alto risco.
- Medir **dois erros**: abuso que passa (falso-negativo) **e** uso legítimo bloqueado (over-refusal / falso-positivo).
- Defesa em **camadas**; nenhuma camada única é suficiente.

## Analogia

Segurança de prédio: catraca na entrada (input), crachá por andar (autorização de tool), cofre com dupla chave (HITL), câmeras (audit). Colocar um segurança só na porta dos fundos, enquanto o abuso entra pelo estacionamento, não fecha o caminho.

## Conceitos-chave

### Pontos de colocação

| Ponto | Exemplos de controle | Fecha qual caminho | Custo para uso legítimo |
|-------|----------------------|--------------------|-------------------------|
| **Entrada** (pré-modelo) | Validação de schema/tamanho, rate limit, classificador leve (modelo pequeno) de triagem, autenticação | Payloads malformados, abuso em volume, jailbreak óbvio | Falso-positivo bloqueia usuário real |
| **Contexto/prompt** | Delimitação de conteúdo não confiável, instruções de escopo, system prompt restrito | Desvio de tarefa simples | Probabilístico; contornável |
| **Escolha/execução de tool** | Allowlist por tarefa, permissões mínimas, args validados, quotas, **hooks `PreToolUse`** | Ação indevida, exfiltração, escalonamento | Baixo se bem escopado |
| **Saída** (pós-modelo) | Validação de schema, filtro de PII/segredos, checagem de groundedness, allowlist de URLs/destinatários | Vazamento, conteúdo indevido, links maliciosos | Latência; falso-positivo |
| **Ação irreversível** | Gate HITL ([5.4](./54-hitl-checkpoints.md)), idempotência | Dano financeiro/legal | Atraso só onde importa |
| **Observabilidade** | Audit log, alertas, amostragem | Detecta e investiga | Nenhum no fluxo |

### Do caminho de misuse ao controle

```
1. Quem abusa? (usuário malicioso, conteúdo de terceiro, insider)
2. Qual ativo? (dados, dinheiro, ação, reputação)
3. Qual o caminho? (input → modelo → tool → efeito)
4. Onde um controle DETERMINÍSTICO corta o caminho?
5. Qual o efeito no uso legítimo? (medir over-refusal)
```

### Determinístico vs probabilístico

| Tipo | Quando usar | Limite |
|------|-------------|--------|
| **Determinístico** (permissão, allowlist, schema, limite de valor, hook) | Ação com side effect, dado sensível | Só cobre o que foi codificado |
| **Probabilístico** (instrução, classificador, judge) | Triagem de intenção, conteúdo aberto | Pode errar; não é fronteira de segurança |

### Anti-padrões de posicionamento

| Anti-padrão | Problema |
|-------------|----------|
| Guardrail só no **system prompt** para proteger ação financeira | Contornável por injeção; sem garantia |
| Filtro de **saída** para impedir ação já executada | Tarde demais; o efeito ocorreu |
| Bloquear **categoria inteira** de pedidos legítimos | Over-refusal; usuários migram para atalhos inseguros |
| Guardrail no **cliente/UI** apenas | Contornável chamando a API direto |
| Classificador sem **medir falso-positivo** | Degrada produto sem prova de ganho |

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Adicionar 'nunca faça X' ao system prompt" | Probabilístico; não fecha o caminho |
| "Bloquear todas as consultas com palavra-chave sensível" | Alto falso-positivo; degrada uso legítimo |
| "Filtro de saída" para ação com efeito no tool | A tool já executou |
| "Revisar logs depois" | Detecção ≠ prevenção |
| "Trocar para modelo mais robusto" | Não substitui controle de arquitetura |
| "Mais um classificador na entrada" quando o abuso vem por **tool result** | Posição errada: o caminho não passa pela entrada |

## Exemplo corporativo

**Banco — assistente interno com tool `export_report(customer_ids[])`.** Risco: analista (ou injeção em documento) exporta base inteira.

- Caminho de misuse: modelo chama `export_report` com 50 mil IDs.
- Controle que fecha: **no tool/wrapper** — limite `max_ids=200`, escopo por carteira do usuário (autorização do usuário final, não do agente), quota diária, destino apenas para domínio corporativo, audit log.
- Uso legítimo preservado: exports pequenos continuam automáticos; volumes maiores → fluxo com aprovação.
- Rejeitado: "instruir o modelo a não exportar muitos clientes" (probabilístico) e "bloquear a palavra 'export'" (over-block).

## Snippets

Guardrail determinístico no wrapper da tool:

```python
def export_report(user, customer_ids, destination):
    if len(customer_ids) > 200:
        raise PolicyDenied("max_ids=200; solicite aprovação")
    if not set(customer_ids) <= user.portfolio_ids:      # autorização do USUÁRIO final
        raise PolicyDenied("fora do escopo do usuário")
    if not destination.endswith("@corp.example"):
        raise PolicyDenied("destino externo bloqueado")
    audit.log("export_report", user=user.id, n=len(customer_ids), dest=destination)
    return _do_export(customer_ids, destination)
```

Hook `PreToolUse` (Claude Code / Agent SDK) como camada extra: ver Foundations [1.5 Hooks](../../../modulo-12-certificacao-architect-foundations/1-agentic-architecture-orchestration/conteudo/15-agent-sdk-hooks.md).

Camadas completas: [`../exemplos/casos-corporativos.md`](../exemplos/casos-corporativos.md).

## Checklist

- [ ] Descrever um caminho de misuse e o ponto onde o controle determinístico o corta
- [ ] Citar 2 erros a medir (abuso que passa e uso legítimo bloqueado)
- [ ] Explicar por que system prompt não é fronteira de segurança
- [ ] Identificar posição errada de guardrail em um cenário

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [→ 5.2 Prompt injection](./52-prompt-injection.md)
- D3: [3.1 Tools com menor privilégio](../../03-integration/conteudo/31-least-privilege-tools.md)
- Anthropic docs: *Mitigate jailbreaks and prompt injections*, *Streaming refusals*
