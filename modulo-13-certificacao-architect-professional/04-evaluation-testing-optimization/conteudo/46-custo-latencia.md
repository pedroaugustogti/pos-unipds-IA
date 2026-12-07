# 4.6 — Otimização de custo e latência

> **CCAR-P · D4 Evaluation, Testing, and Optimization · 4.6**
> Fonte: Exam Guide v1.1 + docs Anthropic (*Prompt caching*, *Batch processing*, *Reducing latency*)

## Objetivo de aprendizado

Ler **telemetria** (incluindo **cache hit rate**), identificar a alavanca certa e especificar otimização de custo/latência **sem violar o piso de qualidade**.

## O que a prova valida

- Começar pela **medição**: onde estão os tokens e o tempo (input vs output, cache, turnos, tools).
- **Cache hit rate baixo** → investigar **estabilidade do prefixo** antes de culpar o cache.
- Toda otimização é validada contra o **piso de qualidade** (gate de eval de [4.2](./42-evals-processos-negocio.md)).
- Escolher a alavanca por **tipo de carga**: interativa (latência) vs batch (custo).

## Analogia

Conta de energia alta: primeiro leia o medidor por cômodo; depois troque o chuveiro, não a casa inteira. Se desligar a geladeira economiza mas estraga comida, violou o piso.

## Conceitos-chave

### Alavancas

| Alavanca | Reduz | Como | Risco / piso de qualidade |
|----------|-------|------|---------------------------|
| **Prompt caching** | Custo input + latência (TTFT) | `cache_control` em prefixo estável (tools → system → exemplos → docs) | Prefixo instável → miss; verificar mínimo de tokens cacheáveis e TTL |
| **Tier de modelo menor** | Custo + latência | Roteamento: menor para tarefas simples, maior para difíceis | Regressão em casos difíceis → eval por fatia |
| **Batch API** | Custo (desconto) | Cargas não interativas e tolerantes a atraso | Não serve para SLA síncrono |
| **Limitar output** | Custo + latência (output domina) | `max_tokens`, formato conciso, structured output | Truncar resposta necessária |
| **Reduzir contexto** | Custo + latência | Retrieval mais seletivo, summarização, descoberta progressiva de tools | Perder fato necessário → groundedness cai |
| **Paralelizar tools/subagentes** | Latência | Calls independentes em paralelo | Mais tokens totais; ordem de side effects |
| **Menos turnos** | Custo + latência | Tool consolidada, instruções mais claras | Over-fitting a um fluxo |
| **Reasoning effort/thinking budget** | Custo + latência | Reduzir em tarefas simples | Queda em raciocínio difícil |
| **Streaming** | Latência **percebida** | Mostrar tokens conforme saem | Não reduz tempo total nem custo |

### Telemetria que importa

| Campo (`usage`) | Significado |
|-----------------|-------------|
| `input_tokens` | Input **não** lido/gravado em cache (após o último breakpoint) |
| `cache_creation_input_tokens` | Tokens gravados no cache (escrita custa mais que input base) |
| `cache_read_input_tokens` | Tokens lidos do cache (leitura bem mais barata) |
| `output_tokens` | Geração (geralmente o maior custo por token e principal fator de latência) |

```
cache_hit_rate = cache_read_input_tokens /
                 (cache_read_input_tokens + cache_creation_input_tokens + input_tokens)
```

> Consulte a página de pricing vigente para multiplicadores exatos (leitura de cache ≈ fração do input base; escrita com sobretaxa; TTL padrão curto, com opção estendida). Não decore números; decore a **forma** da decisão.

### Diagnóstico de hit rate baixo

| Evidência | Causa provável | Correção |
|-----------|----------------|----------|
| `cache_creation` alto em toda chamada, `read` ≈ 0 | Prefixo muda a cada request (timestamp, ID de usuário, ordem de tools) | Mover dinâmico para **depois** do breakpoint; ordem determinística |
| Hit alto de manhã, ~0 à tarde | Intervalo entre requests > TTL | Keep-alive/TTL estendido ou aceitar |
| Cache nunca grava | Prefixo abaixo do mínimo de tokens cacheáveis | Agrupar conteúdo estático, mover breakpoint |
| Hit cai após deploy | Mudança de system prompt/tools invalidou cache | Esperado; medir recuperação |
| Muitos breakpoints | Fragmenta o cache sem ganho | Poucos breakpoints no limite estável |

### Piso de qualidade

Defina antes: `qualidade ≥ baseline − margem` por fatia. Cada otimização roda no harness e só vira release se passar. Registrar **trade-off** em ADR ([6.2](../../06-stakeholder-lifecycle/conteudo/62-architecture-decision-records.md)).

## Armadilhas de prova

| Opção tentadora | Por que erra |
|-----------------|--------------|
| "Trocar tudo para o modelo menor" | Sem eval por fatia, viola piso de qualidade |
| "Ativar caching" quando o prefixo tem timestamp no início | Hit rate continua ~0; o problema é estabilidade do prefixo |
| "Batch API" para chat em tempo real | Assíncrono; quebra SLA |
| "Streaming reduz custo" | Reduz latência percebida, não custo |
| "Reduzir max_tokens" sem checar truncamento | Respostas cortadas = falha de qualidade |
| "Cortar contexto aleatoriamente" | Perde fatos; groundedness despenca |
| Otimizar só custo médio | p95/p99 e fatias de cauda é onde estoura SLO |

## Exemplo corporativo

**Fintech — assistente de atendimento (system prompt 9k tokens + 40 tools).** Telemetria semanal: `cache_read` ≈ 2% apesar de caching "ativado".

Achado: o system prompt iniciava com `Hoje é {timestamp}` e `{customer_name}` → prefixo mudava em toda chamada.

Correção: bloco estático (tools + política + few-shots) primeiro com `cache_control`; data/cliente no **fim** (após breakpoint). Resultado simulado: hit 2% → 85%, custo input −55%, TTFT −40%. **Gate**: eval de regressão com piso (FCR ≥ baseline − 1 pp; over-refusal ≤ 3%) passou antes do rollout; qualidade monitorada por 2 semanas.

## Snippets

```python
def cache_hit_rate(usage) -> float:
    read = usage.cache_read_input_tokens or 0
    write = usage.cache_creation_input_tokens or 0
    fresh = usage.input_tokens or 0
    total = read + write + fresh
    return read / total if total else 0.0
```

```python
system = [
    {"type": "text", "text": STATIC_POLICY_AND_FEWSHOTS,
     "cache_control": {"type": "ephemeral"}},       # estável → vai para cache
    {"type": "text", "text": f"Data: {today}\nCliente: {customer}"},  # dinâmico → depois
]
```

Telemetria agregada + gate de qualidade: [`../exemplos/cache_telemetry.py`](../exemplos/cache_telemetry.py).

## Checklist

- [ ] Calcular cache hit rate a partir de `usage`
- [ ] Listar 3 causas de hit baixo e a correção de cada
- [ ] Escolher alavanca para carga interativa vs batch
- [ ] Declarar o piso de qualidade e o gate antes de otimizar

## Ver também

- [ESTUDO.md](./ESTUDO.md) · [← 4.5](./45-causa-raiz-logs.md) · [→ 4.7](./47-migracao-versao-modelo.md)
- D2: [2.4 Contexto e tokens](../../02-models-prompting-context/conteudo/24-contexto-tokens.md) · [2.5 Cache breakpoints](../../02-models-prompting-context/conteudo/25-cache-breakpoints.md)
- D3: [3.3 Restrição de desempenho](../../03-integration/conteudo/33-restricao-desempenho.md)
