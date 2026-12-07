# 1.6 — Superfície de implantação e runtime de agente

> **CCAR-P · D1 Solution Design and Architecture · 1.6**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [docs.anthropic.com](https://docs.anthropic.com) · [Agent SDK](https://docs.anthropic.com/en/docs/claude-code/sdk) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Escolher **duas coisas independentes**:

1. **Superfície de implantação (onde o modelo roda/é acessado):** Anthropic API (first-party), **Amazon Bedrock**, **Google Vertex AI**, **Microsoft Foundry**.
2. **Runtime do agente (onde o loop roda):** loop próprio na **Messages API**, **Agent SDK / Claude Code headless** (self-hosted), ou **Claude Managed Agents** (hospedado pela Anthropic).

Sob **residência de dados, conformidade, disponibilidade de modelo e ownership operacional**, justificando trade-offs de latência, features, hosting, estado de sessão, sandbox e custódia de dados. **Restrição dura vence preferência.**

## Conceitos-chave

### Superfícies

| Superfície | Pontos fortes | Trade-offs |
|-----------|---------------|-----------|
| **Anthropic API** | Features novas primeiro (betas, tools novas); contrato direto; Managed Agents disponível | Dados saem do perímetro do cloud da empresa; residência depende dos controles oferecidos pela Anthropic |
| **Bedrock** | Dentro do perímetro AWS (IAM, VPC endpoints, PrivateLink, CloudTrail, atestações/compliance da AWS) | Features podem chegar **depois**; quotas/regiões próprias; ownership do runtime é seu |
| **Vertex AI** | Perímetro GCP (IAM, VPC-SC, atestações do Google Cloud) | Idem: lag de features, disponibilidade regional de modelo |
| **Microsoft Foundry** | Perímetro Azure/Entra ID, governança Microsoft | Idem; confirmar disponibilidade do modelo/feature |

> Verifique sempre a matriz atual de features por plataforma na documentação; a prova testa o **princípio** (residência atestada = restrição dura; features podem atrasar), não uma tabela decorada.

### Runtimes

| Runtime | Quem hospeda o loop/estado | Quando | Trade-offs |
|---------|---------------------------|--------|-----------|
| **Messages API (loop próprio)** | Você: chama a API, executa tools, mantém histórico | Controle total, fluxos simples, workflow determinístico, qualquer superfície | Você implementa loop, retry, estado, sandbox |
| **Agent SDK / Claude Code headless (self-hosted)** | Você: processo em seu ambiente (CI, container) com tools de arquivo/bash, MCP, subagentes, permissões | Agente de código/arquivo/pesquisa com harness pronto, mas dentro do **seu** perímetro | Você opera infra, sandbox, segredos, sessões |
| **Claude Managed Agents** | **Anthropic** hospeda loop, sessão e sandbox | Quer reduzir ops de estado/sandbox; não há restrição de residência que proíba | Dados trafegam/ficam na infra da Anthropic; menos controle; só onde disponível |

### Decisão em cascata

1. **Restrição dura de residência/perímetro?** (inputs do modelo não podem sair do cloud X) → superfície = **marketplace/serviço do cloud X** (Bedrock/Vertex/Foundry). Isso **elimina** runtime hospedado pela Anthropic se ele violar o perímetro.
2. **Modelo/feature indispensável disponível nessa superfície?** Se não → renegociar requisito, esperar, ou escolher outro cloud atestado. Não "espelhar dados".
3. **Quem opera estado de sessão e sandbox?** Se a superfície exige self-host → Messages API loop ou Agent SDK; arcar com ops.
4. **Preferências** (velocidade de features, conveniência do hosting) → só decidem **dentro** do que sobrou.

### Residência ≠ ZDR

| Conceito | O que resolve |
|----------|---------------|
| **Residência/perímetro** | **Onde** dados são processados/armazenados; quem os acessa |
| **ZDR (zero data retention)** | **Quanto tempo** o provedor retém dados após processar |

ZDR **não** prova que dados ficaram dentro do perímetro. Residência atestada não se resolve com ZDR.

### Estado de sessão, sandbox, custódia

| Aspecto | Messages loop | Agent SDK self-hosted | Managed Agents |
|---------|---------------|----------------------|----------------|
| Estado/histórico | Você persiste | Sessões no seu host | Anthropic |
| Sandbox de execução (bash/código) | Você constrói | Você isola (container/VM) | Fornecido |
| Custódia dos dados | Sua | Sua (+ superfície do modelo) | Anthropic |
| Observabilidade | Total | Total (hooks, logs) | Via APIs/eventos da plataforma |

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| "ZDR resolve residência" | ZDR = retenção; residência = localização/perímetro |
| "Espelhar documentos no cloud da firma e chamar a API pública" | Inputs do modelo ainda saem do perímetro |
| "Os três times ficam satisfeitos sem trade-off" | Quase sempre há trade-off; rejeitar "sem custo" |
| Priorizar velocidade de features sobre residência atestada | Compliance é restrição dura |
| Supor que todo runtime está em toda superfície | Verificar disponibilidade |
| Confundir superfície com runtime | São decisões separadas |
| Esquecer ownership: self-host = você cuida de sessão/sandbox/segredos | Declarar o custo operacional |

## Exemplo corporativo

**Contract assistant de uma firma financeira (Amostra 1 do guia).**

| Stakeholder | Quer | Tipo |
|-------------|------|------|
| Jurídico | Entradas do modelo dentro do perímetro do cloud atual | **Restrição dura** |
| Produto | Features novas rápido | Preferência |
| Plataforma | Anthropic hospedar o loop/estado | Preferência |

Decisão: **superfície = marketplace do cloud da firma**; runtime = **Messages loop ou Agent SDK self-hosted** no mesmo cloud; aceitar (1) atraso de features, (2) ownership de sessão/sandbox. Registro completo em [`../exemplos/caso-02-contract-assistant-residencia.md`](../exemplos/caso-02-contract-assistant-residencia.md).

## Snippet de código

Seleção por restrições (TypeScript):

```ts
type Surface = "anthropic" | "bedrock" | "vertex" | "foundry";
type Runtime = "messages_loop" | "agent_sdk_selfhosted" | "managed_agents";

interface Req {
  inputsMustStayInCloud?: "aws" | "gcp" | "azure";
  needsFeatureNow?: boolean;           // preferência
  wantsHostedRuntime?: boolean;        // preferência
}

export function decide(r: Req): { surface: Surface; runtime: Runtime; tradeoffs: string[] } {
  if (r.inputsMustStayInCloud) {
    const surface = { aws: "bedrock", gcp: "vertex", azure: "foundry" }[r.inputsMustStayInCloud] as Surface;
    return {
      surface,
      runtime: "agent_sdk_selfhosted",     // ou messages_loop; hosted viola perímetro
      tradeoffs: ["feature lag", "own session state", "own sandbox", "confirm model availability"],
    };
  }
  return {
    surface: "anthropic",
    runtime: r.wantsHostedRuntime ? "managed_agents" : "messages_loop",
    tradeoffs: r.wantsHostedRuntime ? ["data on Anthropic infra"] : ["own loop/state"],
  };
}
```

Mesma app via Bedrock (Python, SDK Anthropic):

```python
from anthropic import AnthropicBedrock

client = AnthropicBedrock(aws_region="us-east-1")   # IAM/VPC endpoint, sem sair do perímetro AWS
resp = client.messages.create(
    model="anthropic.claude-sonnet-4-5-20250929-v1:0",  # ID depende da região/versão — confirmar
    max_tokens=1024,
    messages=[{"role": "user", "content": "Resuma a cláusula 7."}],
)
```

ADR de superfície (YAML):

```yaml
adr: ADR-014
hard_constraints: ["model inputs stay in AWS perimeter (attested)"]
preferences_overridden: ["fastest feature adoption", "vendor-hosted agent loop"]
decision: { surface: bedrock, runtime: agent_sdk_selfhosted }
accepted_tradeoffs: ["new features lag first-party API", "we own session state + sandbox"]
rejected: [{ option: "ZDR on first-party API", reason: "retention != residency" }]
```

## Checklist

- [x] Separei decisão de **superfície** da decisão de **runtime**
- [x] Classifiquei cada requisito como restrição dura ou preferência
- [x] Residência atestada decide a superfície; ZDR não substitui
- [x] Declarei trade-offs: features, hosting, estado, sandbox, custódia
- [x] Confirmei disponibilidade de modelo/feature na superfície escolhida
- [x] Rejeitei "sem trade-off" e "espelhar dados"

## Ver também

- [1.5](./15-decisoes-orientadas-valor.md) · [ESTUDO.md](./ESTUDO.md)
- Exemplo: [`../exemplos/caso-02-contract-assistant-residencia.md`](../exemplos/caso-02-contract-assistant-residencia.md)
- Guia PT (Amostra 1, gabarito A): [Exam Guide PT-BR](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- Agent SDK em operação (D7): [`../../07-developer-productivity-ops/conteudo/72-agent-sdk-config.md`](../../07-developer-productivity-ops/conteudo/72-agent-sdk-config.md)
- [Claude on Amazon Bedrock](https://docs.anthropic.com/en/api/claude-on-amazon-bedrock) · [Claude on Vertex AI](https://docs.anthropic.com/en/api/claude-on-vertex-ai)
