# D5 — Governance, Safety, and Risk Management (16%)

> 6 objetivos · [mapa](../../README.md#mapa-dos-objetivos-blueprint) · Exam Guide v1.1

## O que a prova valida

Guardrails no caminho de misuse; prompt injection (RAG, tools, MCP, Skills); ranking de riscos por exposição; HITL por reversibilidade/stakes; controles arquiteturais de conformidade; identificação e mitigação de bias por fonte.

## Trilha

| Obj | Arquivo | One-liner |
|-----|---------|-----------|
| 5.1 | [51-posicionamento-guardrails.md](./51-posicionamento-guardrails.md) | Fechar misuse path sem bloquear uso legítimo |
| 5.2 | [52-prompt-injection.md](./52-prompt-injection.md) | Conteúdo não confiável ≠ instrução; limitar raio de dano |
| 5.3 | [53-avaliacao-riscos.md](./53-avaliacao-riscos.md) | Ranking por exposição (inclui quota e supply-chain) |
| 5.4 | [54-hitl-checkpoints.md](./54-hitl-checkpoints.md) | Gate só no irreversível (Amostra 3) |
| 5.5 | [55-controles-conformidade.md](./55-controles-conformidade.md) | Obrigação → controle: residência, ZDR, PII, audit, tenant |
| 5.6 | [56-bias-mitigacao.md](./56-bias-mitigacao.md) | Fonte (dados / prompt / avaliação) → mitigação |

Sequência: 5.1 → 5.2 → 5.3 (superfície e prioridade) → 5.4 (última barreira) → 5.5 (controles regulatórios) → 5.6.

## Mapa mental

```
Risco (5.3) ─► onde cortar? (5.1) ─► entrada não confiável? (5.2)
                    │                        │
                    ▼                        ▼
         controle determinístico ◄──── privilégio mínimo / egress
                    │
          irreversível? ─► HITL (5.4)
                    │
   obrigação legal? ─► controle arquitetural (5.5) ─► audit
   disparidade?     ─► fonte → mitigação (5.6)
```

## Hábitos D5

- Amostra 3 = **B**: gate só no billing change irreversível; e-mail restrito ao endereço cadastrado; audit log reverte contato
- **Confidence threshold ≠ controle determinístico**
- **Review pós-execução não impede cobrança**
- Gate **no plano** não protege a **execução**
- System prompt **não** é fronteira de segurança; allowlist/permissão é
- Injeção indireta: **cortar uma perna** do trifecta (dados privados · conteúdo não confiável · saída externa)
- v1.1: não decorar siglas (GDPR/HIPAA/FedRAMP) — **mapear obrigação → controle**
- **ZDR ≠ residência**
- Bias: **diagnosticar a fonte** antes de mitigar; remover atributo ≠ remover proxy

## Exemplos

[`../exemplos/README.md`](../exemplos/README.md): `hitl_gate_workflow.py`, `hitl-policy.yaml`, `injection_defense.py`, `risk-register.yaml`, `compliance-controls-map.yaml`, `bias_disparity_check.py`, `casos-corporativos.md`.

## Checklist

- [ ] Mapear 6 passos → onde precisa HITL (Amostra 3)
- [ ] Controles contra injection via retrieval/MCP/Skills
- [ ] Ranquear 4 riscos por exposição
- [ ] Traduzir 4 obrigações em controles arquiteturais
- [ ] Diagnosticar fonte de bias (dados / prompt / avaliação) com teste diferencial
- [ ] Amostra 3 do guia sem consultar

## Ver também

- [Domínio 5 README](../README.md) · [D4](../../04-evaluation-testing-optimization/conteudo/ESTUDO.md)
- Guia PT: [../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
