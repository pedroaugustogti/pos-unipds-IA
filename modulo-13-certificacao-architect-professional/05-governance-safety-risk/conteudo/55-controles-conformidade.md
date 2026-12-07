# 5.5 — Controles arquiteturais para obrigações de conformidade

> **CCAR-P · D5 Governance, Safety, and Risk Management · 5.5**
> Fonte: Exam Guide v1.1 + docs Anthropic (data residency, zero data retention, Bedrock/Vertex/Foundry, Claude Code enterprise)

## Objetivo de aprendizado

Traduzir **obrigações de conformidade** em **controles arquiteturais**: **residência/superfície**, **retenção/ZDR**, **detecção e redação de PII**, **audit logging** e **isolamento de tenant**.

## Nota v1.1 — foco em controles, não em siglas

O Exam Guide v1.1 **de-enfatiza nomear** GDPR, HIPAA, FedRAMP etc. A prova pergunta **qual controle arquitetural** satisfaz a obrigação descrita ("dados não podem sair da região X", "nenhum dado de prompt pode ser retido", "toda leitura de registro deve ser rastreável"). Sempre mapear:

```
Obrigação (em linguagem de negócio) → controle arquitetural → evidência (log/config/atestação)
```

## O que a prova valida

- **Restrição dura** (residência, retenção) vence preferência de produto/feature.
- **ZDR ≠ residência**: retenção trata **por quanto tempo** guardam; residência trata **onde processam**.
- Escolher a **superfície** (API first-party, Bedrock, Vertex, Foundry) que atende a restrição, aceitando trade-offs (ex.: features atrasadas).
- **PII**: detectar/redigir **antes** de enviar ao modelo e antes de persistir logs.
- **Audit log** imutável e útil; **isolamento de tenant** forte (não só "no prompt").

## Analogia

Hospital: prontuário não sai do prédio (residência); sala de arquivo só guarda por X anos (retenção); acesso registra quem leu (audit); cada ala só vê seus pacientes (tenant). Uma política não substitui a outra.

## Conceitos-chave

### Obrigação → controle

| Obrigação (negócio) | Controle arquitetural | Evidência |
|---------------------|-----------------------|-----------|
| "Dados de entrada não podem sair da região/perímetro" | **Residência**: superfície/região que processa dentro do perímetro (nuvem do cliente em região fixa; controles de geografia de inferência quando disponíveis) | Config de região, atestações do provedor |
| "Nenhum prompt/resposta pode ser retido pelo provedor" | **ZDR** (acordo/configuração por organização) + não persistir logs com conteúdo | Contrato/config ZDR, política de logging |
| "Dados pessoais não podem chegar ao modelo" / minimização | **Detecção e redação/tokenização de PII** antes da chamada | Testes de recall de PII, logs de redação |
| "Todo acesso a dado sensível deve ser rastreável" | **Audit logging**: quem, quando, qual dado, qual tool, qual decisão | Log imutável (WORM), retenção própria |
| "Clientes não podem ver dados uns dos outros" | **Isolamento de tenant**: credenciais/escopo por tenant, filtro obrigatório no retrieval, namespaces/índices separados, cache segregado | Testes de vazamento cross-tenant |
| "Direito de exclusão" | Armazenamento próprio com TTL/exclusão; **não** colocar PII em vetores sem rastreio | Procedimento de deleção testado |
| "Acesso mínimo" | Menor privilégio por tool/papel; segredos fora do prompt | Revisão de permissões |

### Residência × ZDR × região de armazenamento

| Conceito | Responde | Não responde |
|----------|----------|--------------|
| **Residência/superfície** | **Onde** o dado é processado | Por quanto tempo é retido |
| **ZDR** | **Se/como** o provedor retém prompts/saídas | Onde foi processado |
| **Retenção própria (seus logs)** | O que **você** guarda | O que o provedor processou |
| **Criptografia** | Proteção em repouso/trânsito | Local de processamento |

### Escolha de superfície (visão D5)

| Restrição | Implicação |
|-----------|-----------|
| Inputs **não podem sair** do perímetro da nuvem do cliente | Superfície dentro da nuvem do cliente (ex.: marketplace/hyperscaler com atestações); aceitar atraso de features e **responsabilidade de loop/estado** |
| Só retenção (sem exigência de local) | ZDR na superfície first-party pode bastar |
| Feature recém-lançada indisponível na superfície | Trade-off explícito; não violar restrição dura por feature |

### PII — padrão de pipeline

1. **Detectar** (regex + NER/classificador; validar recall em dados reais).
2. **Redigir/tokenizar** (`<CPF_1>`) com mapa **fora** do modelo.
3. Chamar o modelo com dado minimizado.
4. **Re-hidratar** só no último passo, no sistema autorizado.
5. **Logs**: persistir versão redigida; acesso ao mapa restrito e auditado.

### Isolamento de tenant (não é "pedir ao modelo")

| Camada | Controle |
|--------|----------|
| Identidade | Token por tenant; autorização do **usuário final** propagada às tools |
| Retrieval | Filtro `tenant_id` aplicado **no servidor** (não no prompt); índices/namespaces separados para alto isolamento |
| Cache | Prefixos de cache **sem** dados de outros tenants (o isolamento do provedor é por organização/workspace, não por **seu** tenant: nunca misturar contexto de tenants distintos no mesmo prefixo) |
| Memória/estado | Chave de sessão inclui tenant |
| Logs | Segregados/etiquetados por tenant |
| Teste | Casos adversariais cross-tenant no CI |

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Ativar ZDR" para atender exigência de **residência** | ZDR = retenção, não local |
| "Espelhar/replicar dados na região permitida" enquanto inputs seguem para fora | Inputs ainda saem do perímetro |
| "Instruir o modelo a não revelar dados de outros tenants" | Probabilístico; falha = vazamento |
| "Redigir PII só na resposta" | PII já foi ao modelo/logs |
| "Criptografar" como resposta a requisito de residência | Não altera local de processamento |
| "Usar a feature nova na API first-party" quando a restrição exige perímetro | Restrição dura vence feature |
| "Logs completos com prompts para debug" | Viola retenção/minimização |
| Citar a sigla da lei e parar | A pergunta pede o **controle** |

## Exemplo corporativo

**Seguradora europeia — agente de análise de apólices com dados de saúde.** Exigências do jurídico (em linguagem de negócio): (1) dados de entrada não saem do perímetro da nuvem da empresa na UE; (2) nada retido pelo provedor; (3) cada leitura de prontuário rastreável; (4) corretoras (tenants) não veem dados umas das outras.

| Exigência | Controle |
|-----------|----------|
| 1 | Claude via hyperscaler em região UE já atestada pela empresa; sem rotas para endpoint fora do perímetro |
| 2 | ZDR/config equivalente + logs **só redigidos**, TTL curto |
| 3 | Audit log (tool, `user_id`, `tenant_id`, `record_id`, hash do input, decisão) em armazenamento imutável |
| 4 | Retrieval com `tenant_id` forçado no servidor; índices por corretora; teste cross-tenant no CI |
| + | Pipeline de redação de PII antes da chamada |

Trade-off registrado em ADR: features beta indisponíveis nessa superfície; loop/estado são responsabilidade da equipe.

## Snippets

Mapa obrigação → controle:

```yaml
- obligation: "Inputs não saem do perímetro UE"
  control: residency
  implementation: "Bedrock/Vertex região UE; egress deny-all exceto endpoint regional"
  evidence: [terraform_state, provider_attestation]
- obligation: "Nenhum prompt retido pelo provedor"
  control: zero_data_retention
  implementation: "ZDR (acordo org) + logs redigidos com TTL 7d"
  evidence: [contract, log_policy]
```

Redação de PII:

```python
import re
CPF = re.compile(r"\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b")

def redact(text, vault):
    def sub(m):
        token = f"<CPF_{len(vault)+1}>"
        vault[token] = m.group(0)       # mapa fora do modelo
        return token
    return CPF.sub(sub, text)
```

Mapa completo: [`../exemplos/compliance-controls-map.yaml`](../exemplos/compliance-controls-map.yaml).

## Checklist

- [ ] Traduzir 4 obrigações em controles + evidência
- [ ] Explicar ZDR ≠ residência com exemplo
- [ ] Desenhar pipeline de PII (detectar → redigir → chamar → re-hidratar)
- [ ] Listar 5 camadas de isolamento de tenant
- [ ] Declarar o trade-off de superfície em um ADR

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 5.4](./54-hitl-checkpoints.md) · [→ 5.6](./56-bias-mitigacao.md)
- D1: [1.6 Superfície/runtime](../../01-solution-design-architecture/conteudo/16-superficie-runtime.md) · D3: [3.2 AuthN/AuthZ](../../03-integration/conteudo/32-authn-authz.md)
- Anthropic docs: *Zero data retention*, *Data residency*, *Claude on Amazon Bedrock / Vertex AI / Microsoft Foundry*, Trust Center
