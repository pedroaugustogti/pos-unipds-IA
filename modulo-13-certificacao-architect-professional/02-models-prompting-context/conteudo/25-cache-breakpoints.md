# 2.5 — Cache breakpoints e empacotamento reutilizável (Skills)

> **CCAR-P · D2 Models/Prompting/Context · 2.5**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Prompt caching](https://docs.anthropic.com/en/docs/build-with-claude/prompt-caching) · [Agent Skills](https://docs.anthropic.com/en/docs/agents-and-tools/agent-skills/overview)

## Objetivo

Aplicar **cache breakpoints** e **empacotamento modular/Skills** para que o conteúdo **estável preceda o dinâmico** e o reuso seja máximo. Regra de ouro: *o cache é um prefixo; qualquer byte diferente antes do breakpoint invalida o hit.*

## Conceitos-chave

### Como o cache funciona

| Ponto | Detalhe |
|-------|---------|
| Ordem de prefixo | `tools` → `system` → `messages` |
| Breakpoint | Marcador `cache_control` no **fim** de um bloco; tudo até ali forma o prefixo cacheável |
| Quantidade | Até **4** breakpoints por requisição |
| Lookback | O sistema procura hits em posições anteriores ao breakpoint (janela limitada) |
| TTL | ~5 min por padrão, renovado a cada hit; opção de TTL maior (1 h) |
| Invalidação | Mudar tools, system, ou conteúdo antes do breakpoint invalida a partir dali (mudar tools invalida tudo depois) |
| Mínimo | Prefixo precisa atingir tamanho mínimo de tokens (varia por modelo) |

### Layout: estável → dinâmico

```text
[tools]                      ← raríssimas mudanças    ─┐
[system: papel + regras]     ← muda por release        │ BP1 (fim do system)
[política/KB grande]         ← muda por dia/semana     │ BP2
[few-shot examples]          ← muda por release        ─┘
[histórico de conversa]      ← cresce por turno          BP3 (último turno estável)
[mensagem atual do usuário]  ← dinâmico, sem cache
```

| Posição | Conteúdo | Frequência de mudança |
|---------|----------|----------------------|
| 1 | Tools | Muito baixa |
| 2 | System | Baixa |
| 3 | Documentos de referência | Média |
| 4 | Histórico | Cresce (breakpoint móvel) |
| 5 | Turno atual | Alta — **fora do cache** |

### O que quebra o cache

| Causa | Efeito | Correção |
|-------|--------|----------|
| Timestamp/`request_id`/nome do usuário no início do system | Prefixo diferente a cada call | Mover para a mensagem do usuário (depois do breakpoint) |
| Reordenar tools ou JSON com chaves em ordem instável | Hash diferente | Serialização determinística |
| Alternar parâmetros que afetam cache (ex.: thinking budget, tool_choice, imagens) | Invalida partes | Manter estáveis dentro da sessão |
| Prefixo abaixo do mínimo | Não cacheia | Agrupar conteúdo ou aceitar sem cache |
| Intervalo > TTL entre chamadas | Expira | TTL maior ou keep-warm quando compensa |
| Breakpoint após conteúdo dinâmico | Escrita sem leitura | Mover para antes do dinâmico |

### Empacotamento modular e Skills

| Abordagem | Quando |
|-----------|--------|
| **Prompt modular** (blocos versionados: `persona.md`, `policy.md`, `format.md`) | Compor system prompts por tenant/produto reaproveitando blocos |
| **Skills** (SKILL.md + scripts + recursos) | Procedimentos reutilizáveis carregados **sob demanda** (progressive disclosure: metadata → corpo → arquivos) |
| **Tools sob demanda** | Muitas tools; expor só subconjunto por intenção |

Skills mantêm o contexto base pequeno: só `name`/`description` ficam sempre presentes; corpo e recursos entram quando relevantes — compatível com cache porque a **base estável** não muda.

Cuidado: carregar uma Skill no meio da conversa **adiciona conteúdo ao histórico** (depois do breakpoint estável), não altera o prefixo anterior.

### Multi-tenant

- Prefixo **comum** (tools + regras globais) cacheado e compartilhado.
- Parte **por tenant** (políticas do cliente) vem **depois** do breakpoint comum.
- Nunca colocar dado de tenant antes do prefixo comum.

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| Dado dinâmico (data/hora, user id) no topo do system | Mover para depois do breakpoint |
| `cache_control` no último bloco (dinâmico) | Breakpoint no fim do **estável** |
| Mais de 4 breakpoints | Limite de 4 |
| Cache sem volume de reuso | Custo de escrita sem retorno |
| Colocar playbook enorme no system de todos os agentes | Skill com progressive disclosure |
| Mudar a lista de tools a cada chamada | Invalida cache; usar subconjuntos estáveis por categoria |
| Achar que Skill substitui controle de acesso | Skill = instrução; permissão é outra camada |
| Esperar hit após TTL expirar | Considerar TTL maior ou aceitar miss |

## Exemplo corporativo

**Plataforma de contact center multi-cliente.** System comum (regras de compliance + formato) 2k; política por cliente 12k; KB por consulta 3k.

Antes: timestamp e nome do cliente no primeiro parágrafo → 0% hit. Depois: `[tools][system comum]` BP1 → `[política do cliente]` BP2 → histórico BP3 → `[contexto da consulta + mensagem]`. Hit rate 88%; custo de entrada −65% (ilustrativo). Layout em [`../exemplos/caso-01-cache-layout.md`](../exemplos/caso-01-cache-layout.md).

## Snippet de código

Request com breakpoints (Python):

```python
resp = client.messages.create(
    model="claude-sonnet-4-5",
    max_tokens=800,
    tools=TOOLS_STABLE,                         # ordem fixa; fim implícito no BP1 via system
    system=[
        {"type": "text", "text": SYSTEM_COMMON,
         "cache_control": {"type": "ephemeral"}},                 # BP1
        {"type": "text", "text": client_policy(tenant_id),
         "cache_control": {"type": "ephemeral"}},                 # BP2 (por tenant)
    ],
    messages=[
        *history_stable,                                          # turnos anteriores
        {"role": "user", "content": [
            {"type": "text", "text": f"[ctx] data={now_iso()} user={user_id}"},  # dinâmico: depois do cache
            {"type": "text", "text": user_message},
        ]},
    ],
)
```

Breakpoint móvel no histórico (TypeScript):

```ts
function withHistoryBreakpoint(msgs: Message[]): Message[] {
  const out = structuredClone(msgs);
  const lastStable = out.length - 2;            // antes do turno atual
  const content = out[lastStable].content as any[];
  content[content.length - 1].cache_control = { type: "ephemeral" };
  return out;
}
```

Skill empacotada (YAML frontmatter):

```yaml
---
name: refund-policy
description: Política de reembolso por categoria. Use quando o cliente pedir estorno ou devolução.
---
# Corpo carregado só quando relevante; scripts/ e references/ lidos sob demanda.
```

## Checklist

- [ ] Ordem: tools → system estável → docs → histórico → turno atual
- [ ] Nenhum dado dinâmico antes de um breakpoint
- [ ] ≤ 4 breakpoints, cada um no fim de um bloco estável
- [ ] Prefixo ≥ mínimo de tokens; reuso dentro do TTL
- [ ] Multi-tenant: comum antes, específico depois
- [ ] Skills/tools sob demanda para manter a base pequena
- [ ] Verifiquei `cache_read_input_tokens` em produção

## Ver também

- [2.4](./24-contexto-tokens.md) · [ESTUDO.md](./ESTUDO.md) · [2.6](./26-reasoning-lifecycle.md)
- Padrão Skills (D1): [`../../01-solution-design-architecture/conteudo/13-selecao-padrao-arquitetural.md`](../../01-solution-design-architecture/conteudo/13-selecao-padrao-arquitetural.md)
- Exemplo: [`../exemplos/caso-01-cache-layout.md`](../exemplos/caso-01-cache-layout.md)
- Packaging (D7): [`../../07-developer-productivity-ops/conteudo/71-packaging-workflows.md`](../../07-developer-productivity-ops/conteudo/71-packaging-workflows.md)
