# Glossário — Claude Code, adoção e termos que confundem (CCAR-P)

> Foco: vocabulário de **D7** (e cruzamentos) que a prova usa de um jeito e o dia a dia de infra/CI usa de outro.  
> Regra de ouro: se a questão fala *chat / champions / Skills / stall / repository-aware*, leia **adoção de ferramenta pelos devs**, não deploy do app.

---

## 1. Mapa rápido: “parece CI” vs “é adoção”

| Termo na prova | Significa | **Não** significa |
|----------------|-----------|-------------------|
| Rollout | Liberar Claude Code (ou config) para times | Deploy do microserviço na AWS |
| Ship / shipping | Entregar Skills/plugins/settings no pacote | `kubectl apply` / release de produção |
| Setup | Configuração inicial do Claude Code no repo/máquina | Bootstrap de cluster |
| Chat | Uso só conversacional (Q&A) | Canal Slack; endpoint de chat do produto |
| Stall at chat | Time parado no Q&A, sem workflow no repo | Job de CI travado |
| Delivery route | Caminho/superfície de **entrega do Claude** (API × Bedrock…) | Rota de rede / ALB (salvo se o cenário for rede de verdade) |

---

## 2. Glossário D7 — adoção e Claude Code

### Claude Code
**O quê:** ferramenta de assistente no ambiente do **desenvolvedor** (CLI/IDE): lê o repo, edita arquivos, roda comandos, pode abrir PR.  
**Contexto prova:** produtividade de engenharia (D7), permissões, hooks, headless/CI.  
**Exemplo:** dev na pasta `payments/` pede “corrija o teste falhando”.

### Chat (neste domínio)
**O quê:** modo de **só perguntar e receber texto** (“o que é X?”, “escreve um exemplo de regex”).  
**Contexto prova:** uso raso; oposto de workflow no repositório.  
**Não é:** Agent SDK em produção, chatbot do cliente final, nem etapa de deploy.

### Stalling at chat / “ficar parado no chat”
**O quê:** após liberar a ferramenta, o time **não avança** para editar/testar/PR no repo — só conversa.  
**Contexto prova:** falha de **adoção**, não falha técnica do modelo.  
**Exemplo:** 80 licenças ativas; métrica de mensagens alta; PRs assistidos ≈ 0.

### Rollout (D7)
**O quê:** plano de **liberação e adoção** do Claude Code (quem, quando, com que pacote, com que suporte).  
**Contexto prova:** piloto → champions → expansão.  
**Não é:** rollout de modelo em produção (aí é D4: shadow/canary) — mesma palavra, **domínio diferente**.

### Setup
**O quê:** o que o dev recebe ao **começar** (CLAUDE.md, settings, plugins, Skills, MCP permitidos).  
**Contexto prova:** “shipping X with the setup” = já vem pronto no dia 1.  
**Exemplo:** clonar o repo e já ter `/fix-tests` disponível.

### Ship / shipping (com setup)
**O quê:** **incluir no pacote de onboarding** Skills, tools, settings — não deixar cada um montar sozinho.  
**Contexto prova:** prática que evita stall (atalhos prontos além do chat).

### Skills
**O quê:** procedimentos empacotados (ex.: `SKILL.md`) que o agente carrega para tarefas repetíveis.  
**Contexto prova:** D7 packaging; também D1 padrão Skills; D3 progressive disclosure.  
**Exemplo:** Skill `/open-pr` com checklist do time.

### Tool integrations / tools
**O quê:** conexões que o agente pode chamar (GitHub, Jira, CI local, MCP servers).  
**Contexto prova:** least privilege; “integrar no setup” = tool já configurada no onboarding.  
**Não é:** automaticamente “substituir o CI da empresa”.

### Repository-aware / ciente do repositório
**O quê:** fluxo em que o agente **trabalha no código do repo** (ler, editar, testar), não só responde genérico.  
**Contexto prova:** contraste com chat solto.  
**Exemplo:** “corrija `src/payments/refund.test.ts` sem mudar a API pública”.

### Champions
**O quê:** pessoas do time que **modelam o uso certo** e ensinam os outros (multiplicadores).  
**Contexto prova:** adoção; demonstrar workflow no repo nas dailies/ Pairing.  
**Não é:** cargo formal obrigatório; é papel de adoção.

### Plugin / marketplace
**O quê:** forma de **empacotar e distribuir** Skills, hooks, commands, agents para muitos times.  
**Contexto prova:** D7.1 — central vs por time; versionamento.  
**Exemplo:** marketplace interno `acme` + plugin `acme-dev-workflow`.

### Managed settings
**O quê:** configurações **impostas pela organização** (não sobrescritas pelo dev à vontade).  
**Contexto prova:** o que é **central/governado** (segurança) vs o que o time customiza (velocidade).

### CLAUDE.md
**O quê:** memória/instruções do projeto para o Claude Code (como o repo funciona, convenções).  
**Contexto prova:** **guidance** (orientação), não enforcement sozinho.  
**Contraste:** hook/permission deny = controle determinístico.

### Permission modes
**O quê:** quão autônomo o agente age (`default`, `acceptEdits`, `plan`, `dontAsk`, `bypassPermissions`, etc.).  
**Contexto prova:** D7.2 — CI headless prefere `dontAsk` + allowlist, não “sempre bypass”.

### Hooks (ex.: PreToolUse)
**O quê:** ganchos que **bloqueiam/auditam** tool calls (ex.: negar `rm -rf`).  
**Contexto prova:** enforcement fora do prompt.

### Headless / CI com Claude Code
**O quê:** Claude Code/Agent SDK rodando **sem humano na frente** (pipeline).  
**Contexto prova:** ainda é o harness do agente; precisa allowlist, `maxTurns`, isolamento.  
**Atenção:** aqui “CI” **é** pipeline — mas a questão de *stall at chat* **não** era sobre isso.

### Agent SDK
**O quê:** biblioteca para embutir o **loop de agente** (tools, turns, permissões) no seu processo.  
**Contexto prova:** runtime self-hosted; ≠ Client SDK (só Messages API).  
**Não confundir com:** “o chat” da questão de rollout — Agent SDK é código; stall é comportamento de adoção.

### Client SDK (`anthropic`)
**O quê:** cliente da Messages API (1 request → 1 response; tool loop você monta).  
**Contexto prova:** D1/D3 — classificação, extração; Agent SDK seria overkill.

---

## 3. Termos vizinhos (outra pergunta, mesma palavra)

### Rollout (D4 — modelo/prompt)
**O quê:** colocar **nova versão de modelo/prompt** em produção por etapas.  
**Sequência típica:** offline → shadow → canary → 100%.  
**Diferença:** aqui o “usuário” é o **tráfego do produto**; em D7 o “usuário” é o **dev com a ferramenta**.

### Delivery route / superfície de entrega
**O quê:** **onde** o Claude é servido (Anthropic API, Bedrock, Vertex, Foundry) e com que região/runtime.  
**Contexto prova:** D1.6 + D6 (CFO / trade-off custo × região obrigatória).  
**Exemplo:** rota barata sem região X + rota cara com residência.

### Shadow test
**O quê:** candidato processa input real; **usuário não recebe** a saída.  
**Contexto:** depois do offline; antes do canary.

### Canary
**O quê:** candidato **serve** uma **fatia pequena** do tráfego real.  
**Contexto:** depois do shadow em high-stakes.

### Offline evaluation
**O quê:** eval em dataset (histórico / holdout / golden) — **sem** tráfego ao vivo.

---

## 4. Frases-âncora para a prova

| Se o enunciado fala… | Domínio mental |
|----------------------|----------------|
| stall, chat, champions, Skills with setup, everyone at once | **D7 adoção Claude Code** |
| dontAsk, hooks, bypassPermissions, headless | **D7 config/CI do agente** |
| shadow, canary, holdout, golden set | **D4 eval / migração** |
| CFO, two delivery routes, region we must use | **D6 stakeholder + D1 superfície** |
| MCP vs API/CLI vs subagent | **D3 conexão** |

---

## 5. Mini-cenário único (D7) — todas as palavras juntas

1. **Rollout:** Acme libera Claude Code para o squad Payments (10 pessoas).  
2. **Setup/ship:** no repo já vêm **Skills** + tool GitHub (**shipping with setup**).  
3. Dev que só pergunta teoria → risco de **stall at chat**.  
4. **Champion** mostra fluxo **repository-aware** (editar teste → rodar → PR).  
5. Time copia; expansão para outros squads.  

Nada disso publica o app Payments em produção.
