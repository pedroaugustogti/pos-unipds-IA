# Configurar o projeto `agent_workflow` na ferramenta Claude (UI)

Este guia é para a tela **Configurações do projeto** (Geral / Memória / Ambiente / …) do Claude com projeto **`agent_workflow`**.

Há **dois ambientes** no seu lab:

| Ambiente | Onde | O que carrega bem |
|----------|------|-------------------|
| **Claude (UI / Duet / Projetos)** | Browser ou app Claude | Instruções, contexto (arquivos), modelos Coordenador/Threads |
| **Claude Code (CLI)** | Pasta `11-lab-agent-workflow-ecommerce` | `CLAUDE.md`, `.claude/`, MCP, hooks, Skills reais |

Use a UI para **estudar o desenho e orquestrar threads**. Use o CLI para **HITL determinístico + MCP + hooks** (prova CCAR-P D5/D7).

---

## 1. Aba Geral

### Nome e ícone

- Nome: `agent_workflow` (ok manter)

### Instruções do projeto

**Substitua** o texto genérico (“Pense passo a passo…”) por isto (cole na caixa):

```text
Você é o lead do laboratório Acme Commerce Support (CCAR-P).

Objetivo: workflow multi-agent de suporte a e-commerce por e-mail:
intake → consulta de cliente → verificação de pagamento → refund (auto ou HITL) → resposta.

Regras de orquestração:
1. Antes de spawnar threads/subtarefas, mapeie as frentes: intake, lookup, payment, gate, reply.
2. Threads/subagentes fazem só leitura (cliente/pedido/pagamento). Movimento de dinheiro (refund) fica no Coordenador + gate HITL.
3. Não invente customer_id, order_id, payment ou refund_id. Use só dados dos arquivos de contexto ou tools.
4. Política HITL: amount_cents ≤ 10000 (R$100) = auto; acima = exige aprovação humana explícita antes de refund.
5. Nunca aprove refund só por “confiança”. Gate é política + confirmação do usuário.
6. Respostas ao cliente em PT-BR, sem PII completa; cite order_id e próximo passo.
7. Demonstre raciocínio em passos curtos e use os exemplos dos e-mails/fixtures do contexto.

Comandos mentais do lab:
- Caso baixo valor: data/inbox/01-refund-request.eml (ORD-1001)
- Caso HITL: data/inbox/02-refund-high-value.eml (ORD-2002)
- Caso só status: data/inbox/03-payment-issue.eml (ORD-3003)
```

### Modelos

Sugestão alinhada ao lab (orquestrador forte + workers baratos):

| Papel | Sugestão | Por quê |
|-------|----------|---------|
| **Coordenador** | Opus (o que a UI chamar de Opus 3.5 / mais capaz) | Lead: mapa de frentes, HITL, reply final |
| **Threads** | Sonnet / “Médio” (ou Haiku se existir) | Triage, lookup, payment — tarefas curtas |

Se Coordenador e Threads estiverem ambos em Opus “cheio”, o lab funciona, mas fica caro e não reflete o padrão “lead forte + subagent leve” da prova.

### Auto-continue

- Pode deixar **ligado** para retomar threads após reset de limite.
- Para sessões de estudo curtas, desligar evita surpresa de consumo.

---

## 2. Painel Contexto (arquivos)

Adicione / mantenha no contexto do projeto (upload ou sync da pasta do lab):

**Essenciais**

| Arquivo | Função |
|---------|--------|
| `docs/architecture.md` | Diagrama do fluxo |
| `policy/hitl-refund.yaml` | Política HITL |
| `AGENTS.md` | Regras compartilhadas |
| `data/inbox/01-refund-request.eml` | Caso auto |
| `data/inbox/02-refund-high-value.eml` | Caso HITL |
| `data/inbox/03-payment-issue.eml` | Caso sem refund |
| `data/store.json` | Fixtures (clientes/pedidos/pagamentos) |

**Úteis**

| Arquivo | Função |
|---------|--------|
| `docs/study/study-map.md` | Mapa CCAR-P |
| `.claude/agents/*.md` | Papéis dos subagents (texto) |
| `.claude/skills/*/SKILL.md` | Procedimentos (na UI viram “conhecimento”; scripts só no CLI) |

Não precisa subir `node_modules/`.

Se existir `NOTES.md` do upgrade “claude.ai → Duet”, pode manter; não substitui a política HITL.

---

## 3. Aba Memória

- Ligue memória do projeto se quiser lembrar decisões de estudo (ex.: “sempre pedir HITL acima de R$100”).
- Evite gravar dados sensíveis reais; o lab é mock.

---

## 4. Aba Ambiente

Se houver variáveis / secrets:

| Variável | Quando |
|----------|--------|
| (vazio no lab mock) | UI sozinha não roda o MCP local |
| `ANTHROPIC_API_KEY` | Só se for usar Agent SDK / API fora do login Pro |

MCP `ecommerce` e hooks Python **não** rodam dentro desta UI de Projeto — isso é no **Claude Code CLI** na pasta do lab.

---

## 5. Aba Avançada / Notificações / Uso

- **Notificações:** opcional (fim de thread, limite).
- **Uso:** acompanhe gasto Opus vs threads.
- **Avançada:** não exclua o projeto; archive só se for aposentar.

---

## 6. Como usar no dia a dia (UI)

1. Abra o projeto `agent_workflow`.
2. No chat:  
   `Processe o caso do e-mail 01-refund-request (ORD-1001) seguindo as instruções e a política HITL do contexto.`
3. Peça explicitamente:  
   `Spawn threads só para triage/lookup/payment; refund decide você (coordenador).`
4. Depois:  
   `Agora o caso 02-refund-high-value — pare antes do refund e peça minha aprovação.`

Isso treina o **desenho multi-agent + HITL**. Para gate em código (PreToolUse exit 2), abra o mesmo lab no CLI:

```powershell
cd "...\11-lab-agent-workflow-ecommerce"
claude
# /resolve-case data/inbox/02-refund-high-value.eml
```

Ver também: [`SETUP-CLAUDE-CODE.md`](./SETUP-CLAUDE-CODE.md).

---

## Checklist rápido

- [ ] Instruções do projeto coladas (bloco da seção 1)
- [ ] Coordenador = modelo forte; Threads = médio/leve
- [ ] Contexto com policy + inbox + store + architecture
- [ ] Teste caso 01 (auto) e caso 02 (HITL verbal na UI)
- [ ] Para MCP/hooks reais → Claude Code na pasta do lab
