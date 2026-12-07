# 5.3 — Avaliação e ranking de riscos

> **CCAR-P · D5 Governance, Safety, and Risk Management · 5.3**
> Fonte: Exam Guide v1.1 + docs Anthropic (rate limits, usage tiers, Claude Code/MCP security)

## Objetivo de aprendizado

Analisar riscos por categoria — **superfície de ataque, modos de falha, esgotamento de tokens/quota, supply-chain** — e **ranquear por exposição** (probabilidade × impacto × alcance), propondo o controle de maior retorno primeiro.

## O que a prova valida

- Ranking baseado em **exposição real da arquitetura**, não em "o risco mais famoso".
- Combinar **probabilidade, impacto, detectabilidade e reversibilidade**.
- Reconhecer **esgotamento de tokens/quota** (DoS econômico) e **supply-chain** (Skills/MCP/dependências) como riscos de primeira classe.
- Tratar primeiro o que tem **alto impacto + alta exposição + sem controle atual**.

## Analogia

Plano de evacuação de prédio: não se prioriza a escada de incêndio do 2º andar pelo medo de fogo, e sim o ponto com **mais pessoas, saída única e sem alarme**.

## Conceitos-chave

### Categorias

| Categoria | Perguntas | Exemplos |
|-----------|-----------|----------|
| **Superfície de ataque** | Que entradas não confiáveis chegam ao agente? Que privilégios ele tem? | RAG aberto, e-mails externos, MCP remoto, tools de escrita, internet pública |
| **Modos de falha** | Como falha sem atacante? | Alucinação, tool error engolido, side effect duplicado, loop infinito, drift de modelo |
| **Esgotamento de tokens/quota** | Quem pode gastar meu orçamento/limite? | Loop agentic sem teto, input gigante, usuário anônimo sem rate limit, fan-out de subagentes, rate limit compartilhado entre produtos |
| **Supply-chain** | O que de terceiros executa ou instrui? | Skills/MCP de terceiros, pacotes, imagens, modelos/embeddings, prompts compartilhados |

### Pontuação de exposição

```
Exposição = Probabilidade (1–5) × Impacto (1–5) × Alcance (1–3)
            ajustar por: Reversibilidade ↑ risco se irreversível; Detectabilidade ↑ risco se silencioso
```

| Fator | Pergunta |
|-------|----------|
| Probabilidade | Atacante/falha precisa de quê? Quão fácil? |
| Impacto | Dinheiro, dados, segurança de pessoas, regulatório, reputação |
| Alcance | 1 usuário · 1 tenant · todos os tenants |
| Reversibilidade | Dá para desfazer? ([5.4](./54-hitl-checkpoints.md)) |
| Detectabilidade | Há log/alerta? Falha silenciosa pesa mais |
| Controle atual | Determinístico? Probabilístico? Nenhum? |

### Registro de riscos (exemplo)

| # | Risco | P | I | A | Score | Controle atual | Ação prioritária |
|---|-------|---|---|---|-------|----------------|------------------|
| R1 | Injeção indireta em e-mail → envio a destino externo | 4 | 5 | 2 | **40** | Nenhum (só prompt) | Allowlist de destino + subagente leitor |
| R2 | Loop agentic sem teto → estouro de quota/custo | 3 | 4 | 3 | **36** | Nenhum | `max_steps`, `max_tokens`, orçamento por tenant |
| R3 | Skill de terceiros com script de rede | 2 | 5 | 3 | **30** | Revisão ad hoc | Repositório interno, hash, sandbox |
| R4 | Alucinação de política interna | 4 | 3 | 2 | **24** | Citação parcial | Groundedness gate + "não sei" |
| R5 | Cobrança duplicada por retry | 3 | 4 | 1 | **12** | Idempotency key | Já mitigado |

### Esgotamento de tokens/quota

| Vetor | Controle |
|-------|----------|
| Loop/retry agentic | `max_steps`, `max_tokens` por tarefa, detector de repetição, timeout |
| Input gigante | Limite de tamanho, truncagem/summarização, rejeição antes do modelo |
| Abuso por usuário/tenant | Rate limit e quota por identidade; orçamento diário com alerta |
| Fan-out de subagentes | Teto de concorrência e profundidade |
| Rate limit compartilhado | Separar workspaces/chaves por produto; fila com prioridade; fallback de roteamento |
| Custo imprevisto | Alertas de gasto, dashboards por tenant, batch para cargas não urgentes |

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| Priorizar o risco de "jailbreak" por ser famoso, ignorando tool de escrita sem controle | Exposição maior está no que tem privilégio + entrada não confiável |
| Ranquear só por impacto | Ignora probabilidade/alcance |
| Tratar esgotamento de quota como "problema de custo", não de risco | É DoS econômico/disponibilidade |
| Ignorar supply-chain porque "é código da comunidade" | Skills/MCP executam com seus privilégios |
| Mitigar o risco já controlado | Prioridade vai ao de **score alto sem controle** |
| Ranking sem considerar reversibilidade | Irreversível sobe de prioridade |

## Exemplo corporativo

**Marketplace — agente de atendimento a vendedores** com acesso a: base de pedidos (leitura), reembolso (escrita), MCP de logística (terceiro), Skill de formatação da comunidade.

Ranking por exposição:

1. **Reembolso com entrada não confiável sem gate** (P4·I5·A2 = 40) → HITL + limite.
2. **Sem teto de steps/tokens e sem quota por vendedor** (36) → budgets.
3. **MCP de logística de terceiro com descrições mutáveis** (30) → pin + revisão + sandbox.
4. **Skill da comunidade com scripts** (24) → internalizar/auditar.
5. Alucinação de política (16) → groundedness gate.

Resultado: plano com 5 controles em ordem de retorno; os 2 primeiros no sprint atual.

## Snippets

```yaml
# risk-register.yaml (extrato; completo em ../exemplos/)
- id: R2
  title: "Loop agentic sem teto → estouro de quota"
  category: token_quota_exhaustion
  probability: 3
  impact: 4
  reach: 3
  reversibility: partial
  detectability: low
  current_control: none
  action: "max_steps=12; max_tokens=50k/tarefa; budget diário por tenant; alerta 80%"
  owner: platform
```

```python
def exposure(p, i, a, irreversible=False, silent=False):
    s = p * i * a
    return s * (1.25 if irreversible else 1) * (1.25 if silent else 1)
```

Registro completo: [`../exemplos/risk-register.yaml`](../exemplos/risk-register.yaml).

## Checklist

- [ ] Citar as 4 categorias e 2 exemplos de cada
- [ ] Calcular exposição de 3 riscos e ordenar
- [ ] Explicar por que esgotamento de quota é risco de segurança/disponibilidade
- [ ] Priorizar "alto score sem controle" antes de refinar o que já está mitigado

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 5.2](./52-prompt-injection.md) · [→ 5.4](./54-hitl-checkpoints.md)
- D3: [3.8 Confiabilidade em produção](../../03-integration/conteudo/38-confiabilidade-producao.md)
- D6: [6.1 Compromissos inviáveis](../../06-stakeholder-lifecycle/conteudo/61-compromissos-inviaveis.md)
