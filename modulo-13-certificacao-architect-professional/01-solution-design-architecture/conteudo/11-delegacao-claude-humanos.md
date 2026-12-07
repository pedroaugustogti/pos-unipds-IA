# 1.1 — Delegação de tarefas: Claude × sistemas × pessoas

> **CCAR-P · D1 Solution Design and Architecture · 1.1**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [docs.anthropic.com](https://docs.anthropic.com) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Decidir, para cada etapa de um processo de negócio, se ela vai para **Claude**, para **código/sistema determinístico**, para um **humano**, ou se é **colaborativa** (Claude propõe, humano decide). A justificativa cobrada na prova usa três eixos: **reversibilidade**, **stakes** (impacto financeiro, legal, reputacional, segurança) e **accountability** (quem responde pelo resultado).

Frase-guia: *Claude faz o que exige linguagem e julgamento flexível; código faz o que exige exatidão e repetibilidade; humano responde pelo que é irreversível ou legalmente atribuído a uma pessoa.*

## Conceitos-chave

### Os quatro destinos de uma tarefa

| Destino | Quando | Exemplos |
|---------|--------|----------|
| **Sistema determinístico (código/regra/SQL)** | Resposta exata, auditável, repetível; envolve **números**, limites, cálculo, validação de schema | Calcular valor de indenização; aplicar limite de alçada; checar prazo de garantia; somar linhas de fatura |
| **Claude** | Entrada não estruturada, variabilidade de linguagem, síntese, classificação, extração, rascunho | Extrair campos de laudo em PDF; classificar tipo de sinistro; redigir resposta ao cliente |
| **Colaborativo (human-in-the-loop)** | Claude agrega valor, mas a decisão final tem stakes/accountability altos ou é irreversível | Rascunho de negativa de cobertura revisado por analista; plano de mudança de cobrança aprovado antes de executar |
| **Humano** | Decisão com responsabilidade legal/ética pessoal, julgamento de relacionamento, exceção sem precedente, ou reversão impossível | Assinatura de parecer jurídico; demissão; aprovação de acordo acima da alçada |

### Os três eixos de justificativa

| Eixo | Pergunta | Efeito na delegação |
|------|----------|---------------------|
| **Reversibilidade** | Se errar, dá para desfazer barato (rollback, estorno, edição)? | Reversível + baixo stake → automatizar; irreversível → gate prévio humano |
| **Stakes** | Qual o custo do erro (R$, vida, compliance, marca)? | Stake alto → humano decide ou aprova; stake baixo → autonomia |
| **Accountability** | Quem a lei/regulador/contrato responsabiliza? | Se a responsabilidade é de uma pessoa/cargo, essa pessoa precisa de poder real de decisão (não carimbo) |

### Matriz de decisão rápida

| | Baixo stake | Alto stake |
|---|---|---|
| **Reversível** | Claude/sistema autônomo + audit log | Claude propõe, sistema aplica; revisão por amostragem + rollback |
| **Irreversível** | Claude + restrição determinística (allowlist) | Gate humano **pré-execução**; Claude só rascunha |

### Números no código, não no modelo

LLMs são probabilísticos. Qualquer coisa que seja **valor monetário, prazo legal, alçada, percentual, contagem ou limite** deve vir de código/dados e ser verificada por código:

- Claude **extrai** `valor_reclamado = 1.250,00` do texto; o **código** valida contra a apólice e calcula o payout.
- Claude **classifica** a categoria; a **tabela de regras** decide a alçada.
- Claude **redige** a mensagem; os números entram por template/variável injetada, não gerados.

### Confiança do modelo ≠ gate de segurança

"Claude disse 95% de confiança" **não** é controle. Auto-reportes de confiança são mal calibrados e podem ser manipulados por prompt injection. Gates confiáveis são **determinísticos**: tipo de ação, valor, alçada, flag de irreversibilidade, allowlist de destinatários. Limiar de confiança serve, no máximo, como **sinal adicional de roteamento** para revisão (nunca como substituto para gate em ação irreversível).

## Armadilhas de prova

| Armadilha | Por que erra | Resposta correta |
|-----------|--------------|------------------|
| "Automatizar tudo, pois Claude é preciso" | Ignora stakes e irreversibilidade | Gate por reversibilidade/stakes |
| "Humano revisa **tudo**" | Gera fila, humano vira carimbo (automation bias), custo alto | Gate só onde risco justifica; amostragem no resto |
| "Claude calcula o valor da indenização" | Aritmética/regra de negócio probabilística | Código calcula; Claude extrai e explica |
| "Limiar de confiança do modelo aprova sozinho" | Confiança ≠ correção; não é controle determinístico | Gate por regra (valor, tipo de ação) |
| "Instruir no prompt 'nunca reembolse > R$ 500'" | Prompt não é controle de acesso | Enforcement na tool/camada de código |
| "Responsabilidade é do modelo" | Accountability é sempre humana/organizacional | Nomear dono do resultado |
| "Humano na etapa de **ler** dados" | Etapa sem side effect e sem stake | Autônomo (menor privilégio) |

## Exemplo corporativo

**Seguradora — processamento de sinistros de garantia estendida.** Fluxo: (1) receber pedido, (2) extrair dados de nota fiscal/laudo, (3) validar cobertura e prazo, (4) calcular indenização, (5) decidir aprovação/negativa, (6) pagar, (7) comunicar cliente.

| Etapa | Destino | Justificativa |
|-------|---------|---------------|
| 1 Receber | Sistema | Fila/webhook, sem julgamento |
| 2 Extrair campos | **Claude** | Documento não estruturado; reversível (revalidado em 3) |
| 3 Validar cobertura/prazo | **Sistema** | Datas e regras exatas |
| 4 Calcular payout | **Sistema** | Número; tabela e fórmula versionadas |
| 5 Decidir (≤ alçada, sem red flags) | Sistema + Claude explica | Regra decide, Claude redige justificativa |
| 5 Decidir (> alçada ou negativa) | **Colaborativo** | Claude resume evidências; analista decide (accountability regulatória, direito de contestação) |
| 6 Pagar | **Sistema** com gate | Irreversível + alto stake → só após aprovação registrada |
| 7 Comunicar | Claude + template | Reversível/editável; números injetados por código |

Matriz completa em [`../exemplos/caso-01-delegacao-garantia.md`](../exemplos/caso-01-delegacao-garantia.md).

## Snippet de código

Gate determinístico independente da confiança do modelo (TypeScript):

```ts
type Decision = "AUTO_APPROVE" | "HUMAN_REVIEW" | "HUMAN_ONLY";

interface ClaimFacts {
  amountBRL: number;          // vindo do código/ERP, não do LLM
  coverageActive: boolean;
  isDenial: boolean;
  fraudFlags: string[];
  llmConfidence?: number;     // informativo, NÃO decide gate
}

const AUTO_LIMIT_BRL = 1_500;

export function routeClaim(f: ClaimFacts): Decision {
  if (f.fraudFlags.length > 0) return "HUMAN_ONLY";
  if (f.isDenial) return "HUMAN_REVIEW";            // accountability regulatória
  if (!f.coverageActive) return "HUMAN_REVIEW";
  if (f.amountBRL > AUTO_LIMIT_BRL) return "HUMAN_REVIEW"; // stake + irreversível
  // confiança só adiciona revisão, nunca remove gate
  if ((f.llmConfidence ?? 0) < 0.7) return "HUMAN_REVIEW";
  return "AUTO_APPROVE";
}
```

Manifesto declarativo da matriz (YAML):

```yaml
delegation:
  - step: extract_fields
    owner: claude
    reversible: true
    stakes: low
  - step: compute_payout
    owner: system
    reason: "numeric, versioned table"
  - step: approve_payment
    owner: human_gate
    when: "amount > 1500 OR is_denial OR fraud_flags"
    reversible: false
    accountable: claims_manager
```

## Checklist

- [ ] Classifiquei cada etapa em sistema / Claude / colaborativo / humano
- [ ] Justifiquei com reversibilidade, stakes e accountability (os três)
- [ ] Nenhum número de negócio é gerado pelo modelo
- [ ] Gates são determinísticos; confiança do modelo não libera ação irreversível
- [ ] Revisão humana tem poder real e volume viável (sem carimbo)
- [ ] Sei explicar por que "revisar tudo" e "automatizar tudo" falham

## Ver também

- [ESTUDO.md](./ESTUDO.md) · próximo: [1.2](./12-avaliacao-arquitetura-e2e.md)
- Exemplo: [`../exemplos/caso-01-delegacao-garantia.md`](../exemplos/caso-01-delegacao-garantia.md)
- Gates e HITL (D5): [`../../05-governance-safety-risk/conteudo/54-hitl-checkpoints.md`](../../05-governance-safety-risk/conteudo/54-hitl-checkpoints.md)
- Guia PT (Amostra 3 — gate por reversibilidade): [Exam Guide PT-BR](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- [Building effective agents](https://www.anthropic.com/engineering/building-effective-agents)
