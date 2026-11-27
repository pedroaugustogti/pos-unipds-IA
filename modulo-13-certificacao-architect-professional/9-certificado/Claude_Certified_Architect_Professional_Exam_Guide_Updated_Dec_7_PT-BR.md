# Guia do Exame Claude Certified Architect – Professional

**Versão 1.1 · Vigência a partir de 7 de dezembro de 2026 · Código do exame: CCAR-P**  
Este guia está sujeito a alterações sem aviso prévio.

---

## 1. Sobre esta certificação

A certificação **Claude Certified Architect – Professional** valida que a pessoa é capaz de **projetar, construir e entregar soluções de IA em nível de produção** com Claude, no papel de arquiteto. Ampliando o escopo da certificação **Claude Certified Architect – Foundations**, destina-se a profissionais técnicos experientes que **possuem o ciclo de vida completo** de uma solução Claude.

Eles projetam e prototipam soluções orientadas por IA, selecionando modelos, arquiteturas, superfícies de implantação e padrões de API adequados a cada caso de uso. Constroem essas soluções ao engenheirar prompts e contexto para orientar o comportamento do modelo e ao integrar Claude a sistemas empresariais por APIs, ferramentas de orquestração e pipelines de dados. Garantem qualidade por meio de avaliação, monitoramento e observabilidade, e incorporam segurança, conformidade e governança ao design. Também atuam de forma multifuncional, comunicando decisões arquiteturais de forma eficaz aos stakeholders.

Este guia é a **referência oficial** para candidatos que se preparam para o exame. Descreve o propósito da credencial, o público-alvo, o formato e o blueprint de conteúdo, a pontuação, as políticas e as regras de conduta. **Leia-o por completo antes de agendar o exame.**

---

## 2. Propósito e valor da credencial

O propósito principal da certificação é fornecer uma **avaliação independente** dos conhecimentos, habilidades e capacidades avançadas necessários para projetar, implementar e governar soluções de IA com Claude em ambientes de produção de forma competente.

Obter a credencial sinaliza a empregadores, clientes e times que o titular consegue traduzir requisitos de negócio em arquiteturas **escaláveis, seguras e confiáveis** usando o ecossistema Claude e ferramentas de IA generativa mais amplas: seleção de modelos, superfícies de implantação e padrões arquiteturais; engenharia de prompts e contexto; integração com sistemas empresariais; avaliação e monitoramento de qualidade; e governança de segurança, conformidade e risco ao longo do ciclo de vida do sistema.

Candidatos aprovados demonstram aplicação efetiva nessas áreas (detalhadas no blueprint da Seção 5).

---

## 3. Público-alvo

A certificação destina-se a profissionais técnicos de **nível médio a sênior** que projetam, constroem e entregam soluções de IA em produção com Claude. O público inclui principalmente **arquitetos de solução, engenheiros de AI/ML, leads técnicos e engenheiros de software sênior** que atuam na interseção entre requisitos de negócio e implementação técnica.

Candidatos tipicamente têm **três ou mais anos** de experiência em arquitetura de sistemas ou engenharia de plataforma, **pelo menos seis meses** de experiência hands-on com Claude em produção, e base sólida em engenharia de software (design modular, separação de responsabilidades, escalabilidade).

Candidatos Professional **possuem ou contribuem de forma significativa** para o ciclo de vida completo de sistemas com Claude — da descoberta à implantação e operacionalização. São responsáveis por traduzir problemas de negócio em soluções de IA escaláveis, incluindo seleção de modelos, prompt engineering, orquestração de tools e agentes, gestão de contexto, segurança contra ataques, conformidade e governança. Lideram decisões arquiteturais, aconselham clientes ou times internos e envolvem segurança, jurídico e executivos em discussões de superfície de ataque e risco. Também depuram sistemas complexos, analisam logs, revisam artefatos técnicos (código, diagramas) e guiam times de implementação até a produção. Atuam tipicamente em serviços financeiros, saúde, varejo, tecnologia, educação e governo.

**Competências esperadas incluem:**
- Projetar arquiteturas Claude empresariais de ponta a ponta (arquiteturas de referência, padrões de integração, escopo de viabilidade sob restrições regulatórias, de segurança e de custo) e liderar decisões até a implantação
- Selecionar modelos, arquiteturas, superfícies de implantação e padrões de API adequados
- Implementar estratégias de prompt engineering e contexto
- Integrar Claude a sistemas de produção (APIs, orquestração, pipelines)
- Aplicar avaliação, monitoramento e observabilidade
- Incorporar segurança, conformidade e governança ao design
- Colaborar com stakeholders e comunicar decisões arquiteturais

O candidato típico trabalha diariamente com **Claude Developer Platform, Agent Skills, Claude Code e Claude Agent SDK, Model Context Protocol e Claude Managed Agents**, e entende como a API Anthropic difere das superfícies **Amazon Bedrock, Google Vertex AI e Microsoft Foundry**. Está à vontade em nuvem de produção, empresas reguladas (residência de dados e auditoria), SaaS multi-tenant, CI/CD, infraestrutura de retrieval, observabilidade/avaliação e gestão de identidade e segredos.

---

## 4. Detalhes do exame em resumo

| Campo | Detalhe |
| --- | --- |
| Credencial | Claude Certified Architect – Professional |
| Código | CCAR-P |
| Nº de itens | 70 (60 pontuados + 10 não pontuados; os não pontuados não são identificados e não afetam a nota) |
| Formato | Múltipla escolha baseada em cenário; cada item indica quantas respostas selecionar |
| Tempo | 120 minutos |
| Entrega | Proctorado: online (OnVUE) e/ou centro de testes, conforme política |
| Pré-requisitos | Nenhum. Foundations é **recomendado**, mas não obrigatório. A credencial é concedida apenas pelo desempenho no exame. |
| Nota de corte | Score escalonado de **720** (escala 100–1.000) |
| Taxa | US$ 175 |
| Validade | 12 meses a partir da data de concessão |
| Resultado | Pass/fail + score escalonado + % por domínio no score report |

---

## 5. Blueprint de conteúdo do exame

| Domínio | Conteúdo | Peso |
| --- | --- | --- |
| 1 | Solution Design and Architecture | 18% |
| 2 | Claude Models, Prompting, and Context Engineering | 13% |
| 3 | Integration | 21% |
| 4 | Evaluation, Testing, and Optimization | 17% |
| 5 | Governance, Safety, and Risk Management | 16% |
| 6 | Stakeholder Communication and Lifecycle Management | 7% |
| 7 | Developer Productivity and Operational Enablement | 8% |
| **Total** | | **100%** |

### Domínio 1: Solution Design and Architecture (18%)

**Delegação de tarefas entre Claude e humanos**  
Determinar quais partes de um processo de negócio devem ir para Claude, permanecer com humanos ou ser colaborativas, justificando por reversibilidade, stakes e accountability.

**Avaliação de arquitetura ponta a ponta**  
Avaliar se uma arquitetura proposta (entrada, processamento, saída, feedback) atende requisitos de escalabilidade, manutenibilidade e controle de acesso, e identificar o componente que falha primeiro sob carga ou condição de confiança.

**Seleção de padrão arquitetural**  
Escolher entre workflow, agentic, augmented-LLM e padrões baseados em Skills, com restrições de reuso, governança e risco, justificando o limite de delegação.

**Decomposição orquestrador / subagente**  
Avaliar decomposição orquestrador/subagente para cargas multi-etapas contra observabilidade e recuperação de erros, identificando onde limites de tarefa, fluxo de controle ou síntese de resultados falham.

**Decisões arquiteturais orientadas a valor**  
Selecionar a opção que maximiza resultado de negócio mensurável sob teto de custo/SLA, pesando features contra pilares de valor (eficiência, transformação, produtividade, custo da solução, SLAs).

**Seleção de superfície de implantação e runtime de agente**  
Escolher superfície (Anthropic API, Bedrock, Vertex AI, Microsoft Foundry) e runtime (loop Messages API, Agent SDK / Claude Code headless self-hosted, Claude Managed Agents) sob residência de dados, conformidade, disponibilidade de modelo e ownership operacional, justificando trade-offs de latência, features, hosting, estado de sessão, sandbox e custódia de dados.

### Domínio 2: Claude Models, Prompting, and Context Engineering (13%)

**Seleção de tier de modelo**  
Escolher o tier Claude que satisfaz latência, custo e qualidade; explicar por que as alternativas falham.

**Diagnóstico e revisão de system prompt**  
Diagnosticar underspecification que gera saída degradada/inconsistente e selecionar revisão que restringe escopo, formato e comportamento sem over-constraining.

**Seleção de técnica de prompting**  
Aplicar zero-shot, few-shot, reasoning solicitado vs. thinking nativo, structured output conforme o padrão de falha e complexidade, sem custo desnecessário de tokens.

**Composição de contexto e economia de tokens**  
Analisar composição e caching sob orçamento de tokens e volume de chamadas para reduzir consumo sem perder informação relevante.

**Cache breakpoints e empacotamento reutilizável**  
Aplicar breakpoints e packaging modular/Skills para que conteúdo estável preceda o dinâmico e maximize reuso.

**Reasoning effort e ciclo de vida de contexto**  
Alocar esforço de reasoning e escolher estratégia (context editing, memory tool, compaction) para agentes de longa duração com requisitos de latência e acurácia.

### Domínio 3: Integration (21%)

**Configuração de tools com least-privilege**  
Avaliar configuração de tools de agente/subagente e decidir o que remover, restringir ou substituir por padrão de acesso eficiente em contexto.

**Postura de autenticação e autorização**  
Identificar exposição de credenciais e escalonamento de privilégio e especificar mitigações.

**Alívio da restrição de desempenho dominante**  
Avaliar mudanças (profundidade de retrieval, tier de modelo, caching, padrão de chamada) quando a restrição dominante é acurácia ou latência, escolhendo a de menor custo para a outra dimensão.

**Lacunas de instrumentação e monitoramento**  
Analisar lacuna de instrumentação em arquitetura agentic escalada onde uma falha passou despercebida e escolher monitoramento que a teria detectado.

**Seleção de arquitetura de retrieval**  
Escolher entre pipeline RAG pré-construído, busca agentic com tools ou corpus completo em contexto; quando indexar, configurar contextual retrieval e fallback.

**Seleção de mecanismo de conexão**  
Avaliar MCP, API/CLI direta e handoff agent-to-agent sob latência, segurança e estado.

**Descoberta progressiva vs. carga monolítica de contexto**  
Comparar progressive discovery com carregar tudo de uma vez sob demandas de contexto e tolerância a latência.

**Controles de confiabilidade em produção**  
Analisar padrões de falha em traces/throughput e especificar controle (rate-limit, retry/backoff, idempotência para tools com side effects, fallback routing) sem efeitos duplicados.

### Domínio 4: Evaluation, Testing, and Optimization (17%)

**Lacunas de cobertura de avaliação**  
Após falha em produção, determinar dimensão ausente (acurácia, groundedness, latência, custo, safety, security) e a métrica que teria detectado pré-release.

**Derivar avaliações de processos de negócio**  
Determinar o que constitui avaliação válida para decisões (troca de modelo/prompt, release gate), derivar critério de sucesso do outcome e misturar metodologias.

**Design de LLM-as-judge e bias**  
Avaliar judge/rubrica inconsistente com revisão humana e corrigir bias (posição, verbosidade, self-preference, judge drift).

**Design experimental para comparação de configuração**  
Aplicar design experimental sob orçamento de amostra/custo para comparar prompts/modelos, incluindo nº de trials por caso.

**Isolamento de causa raiz em logs/traces**  
Isolar entre falha de prompt, retrieval, alucinação, tool/subagente e mismatch de modelo, e especificar correção.

**Otimização de custo e latência**  
Analisar telemetria (incl. cache hit rate) e especificar otimização sem violar piso de qualidade.

**Migração de versão de modelo**  
Avaliar readiness de migração (depreciação + regressões) e escolher resposta (pin, retune prompts, re-baseline evals ou adiar).

### Domínio 5: Governance, Safety, and Risk Management (16%)

**Posicionamento de guardrails**  
Analisar colocação de guardrails contra caminho de misuse e selecionar controle que fecha o caminho sem degradar uso legítimo.

**Superfície de prompt injection e controles**  
Analisar injeção quando o contexto inclui documentos recuperados, resultados de tools, MCP ou Skills de terceiros, e especificar controles.

**Avaliação e ranking de riscos**  
Analisar categorias (superfície de ataque, modos de falha, esgotamento de tokens/quota, supply-chain) e ranquear por exposição.

**Checkpoints human-in-the-loop**  
Definir onde gates humanos devem pausar ações irreversíveis/high-stakes sem travar caminhos de risco aceitável.

**Controles arquiteturais para obrigações de conformidade**  
Avaliar residência/superfície, retenção/ZDR, detecção/redação de PII, audit logging, isolamento de tenant.

**Identificação e mitigação de bias**  
Avaliar evidência de disparidade entre grupos e mitigar conforme a origem (dados vs. framing de prompt vs. design de avaliação).

### Domínio 6: Stakeholder Communication and Lifecycle Management (7%)

**Compromissos inviáveis em requisitos/SLAs**  
Identificar compromisso que a arquitetura Claude não pode cumprir e especificar esclarecimento ou mudança.

**Architecture Decision Records (ADR)**  
Avaliar ADR que falha em tratar restrição de stakeholder e revisar para tornar trade-off e risco residual explícitos.

**Completude do handoff operacional**  
Identificar premissa, dependência ou runbook ausente que bloquearia a operação e especificar documentação.

### Domínio 7: Developer Productivity and Operational Enablement (8%)

**Empacotar e distribuir workflows Claude Code**  
Avaliar packaging/distribuição (skills, hooks, subagents, commands, MCP, marketplace, managed settings) e o que é central vs. por time para rodar seguro sem supervisão.

**Configuração Agent SDK / Claude Code**  
Configurar permission modes (default, acceptEdits, plan, auto, dontAsk, bypassPermissions), hooks, subagents, headless/CI dentro de guardrails.

**Accountability de código gerado por IA**  
Analisar processo de review e identificar controle que preserva ownership humano do código gerado por IA.

---

## 6. Como se preparar

Não há curso único obrigatório. A Anthropic **não garante** que nenhum recurso específico assegure aprovação. Combine experiência hands-on em produção com:

1. Estudar o blueprint (Seção 5) e autoavaliar cada objetivo  
2. Revisar o guia do **Architect – Foundations** (escopo assumido como conhecimento prévio)  
3. Revisar documentação oficial: Developer Platform, Agent Skills, Claude Code/Agent SDK, Managed Agents, MCP, e diferenças Anthropic API vs Bedrock / Vertex / Foundry  
4. Projetar e entregar **pelo menos uma** solução Claude ponta a ponta em produção (modelo/superfície, prompt/contexto, retrieval/tools, suite de avaliação, observabilidade, guardrails em camadas)  
5. Praticar competências Professional: avaliar arquiteturas e decomposições; diagnosticar falhas em logs; calibrar LLM-as-judge; controles de confiabilidade/segurança; guardrails e HITL por reversibilidade; mapear conformidade a controles; revisar requisitos, ADRs e handoffs  
6. Praticar revisão de artefatos de terceiros (diagramas, configs, logs, evals, código)  
7. Completar as questões amostra da Seção 7  

---

## 7. Questões amostra

Itens ilustrativos do estilo e nível cognitivo. **Não** fazem parte do banco ao vivo. Respostas e racional após as questões.

### Amostra 1 · Domínio 1 — Solution Design and Architecture

Uma firma de serviços financeiros projeta um assistente Claude de análise de contratos. O time jurídico exige que documentos de clientes e **todas as entradas do modelo** permaneçam dentro do perímetro do provedor de nuvem já usado pela firma (onde há atestações de residência de dados). O time de produto quer adotar features novas do Claude o mais rápido possível. O time de plataforma prefere que a Anthropic hospede e escale o loop do agente para não ter que gerenciar estado de sessão.

**Qual opção identifica corretamente a restrição que decide a arquitetura e o trade-off que a firma deve aceitar?**

**A.** Implantar pela superfície de marketplace da nuvem da firma; a residência é vinculante; a firma aceita atraso de features e ownership do runtime do agente e do estado de sessão.  

**B.** Implantar na Anthropic API com runtime de agente hospedado; a preferência de hosting é vinculante; a residência é resolvida por zero-data-retention.  

**C.** Implantar na Anthropic API por disponibilidade de features e espelhar documentos no cloud da firma; a disponibilidade de features é vinculante.  

**D.** Implantar pelo marketplace da firma com runtime hospedado; os três requisitos são atendidos sem trade-off.

### Amostra 2 · Domínio 3 — Integration

Um agente Claude registra reembolsos chamando uma tool de pagamentos. Em um pico, a camada de integração recebe muitos erros de rate-limit e o client wrapper faz retry com exponential backoff. No dia seguinte, o financeiro reporta reembolsos duplicados. Traces mostram que cada pagamento duplicado corresponde a request que deu timeout no client **depois** que a tool já tinha executado.

**Qual mudança resolve a falha de forma mais direta sem reintroduzi-la em outro lugar?**

**A.** Aumentar o timeout do client e reduzir o máximo de retries.  

**B.** Anexar uma **idempotency key** a cada chamada de pagamento para a tool retornar o resultado original em retry.  

**C.** Enviar pagamentos em batch durante picos (batch não sofre os mesmos rate limits).  

**D.** Instruir no system prompt o modelo a checar pagamento existente antes de chamar a tool de novo.

### Amostra 3 · Domínio 5 — Governance, Safety, and Risk Management

Um agente de operações processa mudanças de conta em seis passos: ler pedido, buscar conta, rascunhar plano, atualizar contatos, mudar plano de cobrança (gera cobrança pró-rata imediata) e enviar e-mail de confirmação. Por segurança, o time colocou gate humano **antes de cada** tool call. Aprovações acumulam e pedidos esperam horas.

**Qual revisão mantém risco aceitável e remove atraso desnecessário?**

**A.** Remover todos os gates e confiar em review pós-execução do audit log.  

**B.** Manter gate pré-execução **somente** na mudança de plano de cobrança; demais passos sem aprovação; restringir e-mail ao endereço já cadastrado; usar audit log para reverter update incorreto de contato.  

**C.** Manter gate só no plano de update (humano revisa o plano antes de qualquer ação).  

**D.** Trocar gates por limiar de confiança: pedir aprovação só quando o agente reportar baixa confiança.

### Gabarito e racional

**Amostra 1: A.** Residência com atestações existentes é restrição dura: entradas do modelo não podem sair do perímetro da nuvem. Marketplace atende; trade-offs: features atrasam em relação à API first-party e o loop/estado ficam com a firma. ZDR (B) trata retenção, não local de processamento. Espelhar (C) ainda envia inputs para fora. D assume runtime hospedado em toda superfície e ausência de conflito — rejeitar “sem trade-off”.

**Amostra 2: B.** A tool com side effect executou antes do client ver o resultado; cada retry reexecuta a ação. Idempotency key torna o retry seguro. A só reduz a frequência da race. C não cabe bem a ações síncronas com side effect. D depende do modelo; o retry ocorre no wrapper, onde o modelo não vê o resultado anterior.

**Amostra 3: B.** Reversibilidade e stakes definem o gate. Mudança de billing tem efeito financeiro imediato irreversível pelo agente → aprovação prévia. Ler/buscar não têm side effect; update de contato é reversível/auditável; e-mail pode ser restringido deterministicamente. Review pós (A) não impede cobrança. Gate só no plano (C) atrasa tudo e a execução pode divergir. Confidence threshold (D) não é controle confiável para ações irreversíveis.

---

## 8. Como o exame é pontuado

Avaliação **referenciada a critério**: você é medido contra um padrão fixo, não contra outros candidatos.

- **Padrão de aprovação:** definido por estudo formal de standard-setting. Escala **100–1.000**; corte **720**.  
- **Itens não pontuados:** misturados, não identificados, não contam. Reserve tempo para todos.  
- **Relatório:** pass/fail + score escalonado + % correto por domínio (os % por seção **não** decidem pass/fail).

---

## 9. Registro e agendamento

Via **Anthropic Partner Academy** e **Pearson**:

1. Abra a página da certificação no Partner Academy, baixe o Exam Guide e revise Terms & Conditions e Exam Policy.  
2. Clique **Register**, confirme exame e perfil, depois **Continue to Pearson**.  
3. Em Pearson: OnVUE ou centro, data/hora e checkout (desconto de partner, se houver).  
4. Se já registrou: **Go to my Pearson account**.  
5. **Cancelamento/remarcação:** OnVUE até **1h** antes; centro até **48h**. Depois disso, perde a taxa. Remarcar mantém o preço/desconto. Cancelar inicia reembolso automático do pago no checkout Pearson (7–10 dias úteis). Pagamentos via Partner Academy antes de 8h PT de 12/nov/2026: Anthropic reembolsa após cancelamento (pode demorar mais). Se após 10 dias úteis não chegou: `certifications-support@anthropic.com`.

---

## 10. Políticas do exame

**Identificação**  
Documento oficial válido com foto; nome deve bater **exatamente** com o registro. Correção no exam profile do Partner Academy **antes** de confirmar. OnVUE: sync quase em tempo real. Centro: sync 1×/dia — atualize com **≥24h** de antecedência. Você pode atualizar o nome **uma vez**; depois trava. Alterações posteriores: `certifications-support@anthropic.com`.

**Acomodações**  
Solicitar e obter aprovação da Pearson **antes** de agendar: pearsonvue.com/us/en/test-takers/accommodations.

**Retake**  
Após 1ª reprovação: 14 dias; 2ª: 30; 3ª: 90. Até **4** tentativas em 12 meses por exame. Taxa a cada tentativa.

**No-show / atraso**  
Perde a taxa e precisa re-registrar. Prazos de cancel/reschedule na Seção 9.

---

## 11. Experiência no dia e regras de conduta

Ambiente padronizado, seguro e proctorado (online ou centro).

**Durante o exame você deve:**
- Permanecer visível ao proctor/webcam (se online)
- Manter workspace limpo (sem notas, livros, telefones, monitores secundários)
- Não comunicar com outras pessoas
- Não capturar, copiar, fotografar ou reproduzir conteúdo do exame

**Proibido:** celular, smartwatch, smart glasses, headphones, material de estudo, gravadores. Itens permitidos (ex.: rascunho do proctor) seguem a Pearson.

**Má conduta** pode invalidar resultado, revogar credencial(is) e/ou banir de exames futuros.

---

## 12. Confidencialidade e NDA

Antes do exame você deve aceitar NDA: todo conteúdo é propriedade confidencial da Anthropic; não divulgar, reproduzir ou distribuir. Sem aceite, a sessão termina **sem reembolso**.

---

## 13. Manutenção e recertificação

Validade: **12 meses**. Renovação no prazo: revisão do que mudou + assessment **gratuito e não proctorado** no Partner Academy. Se expirar: retomar o exame completo com taxa integral. Mudanças significativas de conteúdo podem exigir retake completo em vez do assessment de renovação. Titulares continuam sujeitos às regras da Seção 11.

---

## 14. Suporte, recursos e privacidade

**Suporte**  
Nome no registro: atualizar exam profile no Partner Academy antes de confirmar. Login/Pearson/desconto/perfil: `certifications-support@anthropic.com`. Dia do exame, checkout, agenda, acomodações, resultados: Pearson em pearsonvue.com/us/en/anthropic.html.

**Recursos / reclamações**  
Apelar em até **14 dias** da notificação (ou da data do exame, para resultado). Conteúdo de itens individuais e outcome do standard-setting **não** são apeláveis.

**Privacidade**  
Dados tratados conforme políticas da Anthropic e da Pearson e leis aplicáveis.

---

## 15. Controle do documento

| Versão | Resumo da mudança | Data |
| --- | --- | --- |
| 1.0 | Publicação inicial | Julho 2026 |
| 1.1 | Objetivos, descrições e itens amostra revisados | Dezembro 2026 |

---

*Tradução PT-BR não oficial a partir do guia oficial (versão 1.1, vigência 7/dez/2026). Em caso de divergência, prevalece o documento em inglês da Anthropic.*
