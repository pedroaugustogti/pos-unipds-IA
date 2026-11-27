# Caso 02 — Contract assistant: residência decide a superfície

> CCAR-P · D1 · Skills 1.6 e 1.2 · [conteúdo](../conteudo/16-superficie-runtime.md) · Amostra 1 do Exam Guide

## Contexto

Firma de serviços financeiros constrói assistente Claude de análise de contratos. Já usa AWS com atestações de residência de dados.

| Stakeholder | Requisito | Classificação |
|-------------|-----------|---------------|
| Jurídico | Documentos de clientes e **todas as entradas do modelo** dentro do perímetro do cloud atual | **Restrição dura** |
| Produto | Features novas do Claude o mais rápido possível | Preferência |
| Plataforma | Anthropic hospedar e escalar o loop (sem estado de sessão próprio) | Preferência |

## Análise das opções (espelha a Amostra 1)

| Opção | Veredito | Por quê |
|-------|----------|---------|
| **A** Bedrock (marketplace AWS), aceitar lag de features e ownership de runtime/sessão | ✅ | Residência vinculante; trade-offs corretos |
| B API Anthropic + runtime hospedado, "ZDR resolve" | ❌ | ZDR = retenção, não local de processamento |
| C API Anthropic + espelhar docs no cloud | ❌ | Inputs do modelo ainda saem do perímetro |
| D Marketplace + runtime hospedado, "sem trade-off" | ❌ | Runtime hospedado pela Anthropic não está no perímetro; sempre há trade-off |

## Arquitetura escolhida

```text
Usuário (SSO) → API Gateway → Contract-Agent (ECS, Agent SDK / Messages loop)
                                  ├─ Claude via Amazon Bedrock (VPC endpoint / PrivateLink)
                                  ├─ Tools: S3 read-only (prefixo por cliente), search index
                                  ├─ Sessão: DynamoDB (TTL) — estado nosso
                                  └─ Logs: CloudWatch/CloudTrail → SIEM
```

## Código

```yaml
# adr-014-surface.yaml
adr: ADR-014
status: accepted
hard_constraints:
  - "Model inputs must stay inside AWS perimeter (attested)"
preferences_overridden:
  - "fastest adoption of new Claude features"
  - "vendor-hosted agent loop / session state"
decision:
  surface: amazon_bedrock
  runtime: agent_sdk_selfhosted     # ou messages_loop
accepted_tradeoffs:
  - "new features may lag first-party API"
  - "we own session store, sandbox, secrets rotation"
  - "confirm model + feature availability per region before each release"
rejected:
  - { option: first_party_api_with_zdr, reason: "ZDR != residency" }
  - { option: mirror_docs_to_cloud,     reason: "inputs still leave perimeter" }
  - { option: managed_agents,           reason: "loop/session outside perimeter" }
review_trigger: "feature gap blocks a P1 requirement for > 2 quarters"
```

```python
# client Bedrock com retry e tenant isolation
import boto3
from anthropic import AnthropicBedrock

client = AnthropicBedrock(aws_region="us-east-1", max_retries=3)

def analyze_clause(tenant_id: str, doc_key: str, question: str) -> str:
    assert doc_key.startswith(f"tenants/{tenant_id}/")   # menor privilégio no código
    text = boto3.client("s3").get_object(Bucket="contracts", Key=doc_key)["Body"].read().decode()
    resp = client.messages.create(
        model="anthropic.claude-sonnet-4-5-20250929-v1:0",  # confirmar ID na região
        max_tokens=1500,
        system="Você analisa contratos. Cite a cláusula. Se não encontrar, diga que não encontrou.",
        messages=[{"role": "user", "content": f"<contrato>{text}</contrato>\n<pergunta>{question}</pergunta>"}],
    )
    return resp.content[0].text
```

```ts
// feature-gate: usar beta somente se a superfície suportar
const FEATURES = { bedrock: { promptCaching: true, newBetaTool: false } };
export const canUse = (surface: keyof typeof FEATURES, f: string) => FEATURES[surface]?.[f as never] ?? false;
```

## Avaliação e2e (1.2)

| Estágio | Risco | Mitigação |
|---------|-------|-----------|
| Entrada | Contrato com texto malicioso (injection) | `<contrato>` como dado; tools read-only |
| Processamento | Throttling Bedrock em fechamento de mês | Fila + backoff + limites por tenant; solicitar aumento de quota |
| Saída | Citação inexistente | Verificação determinística: cláusula citada existe no texto |
| Feedback | Sem trilha | CloudTrail + trace_id por pergunta |

## Lições para a prova

- Separe **superfície** (onde o modelo roda) de **runtime** (onde o loop roda).
- Restrição dura de residência atestada vence preferência de produto/plataforma.
- A resposta correta **nomeia o trade-off aceito** (lag de features + ownership de runtime e sessão).
