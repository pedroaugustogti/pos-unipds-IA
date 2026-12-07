# 2.3 — Técnicas de prompting

> **CCAR-P · D2 Models/Prompting/Context · 2.3**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Prompt engineering](https://docs.anthropic.com/en/docs/build-with-claude/prompt-engineering/overview) · [Extended thinking](https://docs.anthropic.com/en/docs/build-with-claude/extended-thinking) · [Tool use](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/overview)

## Objetivo

Escolher a técnica pelo **padrão de falha** e pela **complexidade**, sem gastar tokens à toa: **zero-shot**, **few-shot**, **reasoning solicitado no prompt (CoT)** vs **thinking nativo (extended thinking)**, e **structured output**.

## Conceitos-chave

### Escolha por padrão de falha

| Falha observada | Técnica | Por quê |
|-----------------|---------|---------|
| Tarefa simples, saída ok | **Zero-shot** claro | Mais barato; exemplos desnecessários |
| Formato/estilo/limite de classe inconsistente | **Few-shot** (3–5 exemplos diversos) | Exemplos ancoram formato e fronteira |
| Erros de raciocínio multi-passo (lógica, matemática, planejamento) | **Reasoning**: CoT no prompt ou **extended thinking** | Dar espaço de computação antes da resposta |
| Saída precisa ser parseada por máquina | **Structured output** (tool com schema / JSON schema) | Garantia de forma; validação |
| Falta de informação | **Contexto/retrieval**, não técnica | Técnica não cria fato |
| Erro aritmético | **Tool/código** | Não resolve com CoT |

### Zero-shot vs few-shot

| | Zero-shot | Few-shot |
|---|---|---|
| Custo | Menor | Tokens dos exemplos (cacheáveis) |
| Quando | Tarefa clara, formato simples | Formato rígido, classes ambíguas, tom específico |
| Risco | Variância de formato | Exemplos enviesados/viciam (copiar superficialmente) |
| Boas práticas | Instrução específica | Exemplos **diversos**, cobrindo bordas; em `<example>` tags; sem contradição com instruções |

### Reasoning solicitado vs thinking nativo

| | CoT no prompt ("pense passo a passo", `<thinking>`) | **Extended thinking** (nativo) |
|---|---|---|
| Como | Instrução no texto; raciocínio sai no conteúdo | Parâmetro `thinking` com `budget_tokens`; blocos `thinking` separados |
| Controle | Formato visível e parseável pela app | Orçamento controlado pela API; raciocínio em bloco próprio |
| Quando | Modelo sem thinking; precisa mostrar raciocínio ao usuário/log; custo simples | Problemas difíceis de verdade (matemática, código, planejamento) |
| Custo | Tokens de saída | Tokens de thinking cobrados como saída |
| Cuidados | Pode vazar raciocínio na resposta final | `max_tokens` > `budget_tokens`; preservar blocos thinking em loops com tool use |

Regra: **não ligar thinking para tarefas simples** (extração, classificação) — só custo e latência. Modelos mais novos oferecem controle de esforço (effort/adaptive) — ver [2.6](./26-reasoning-lifecycle.md).

### Structured output

| Mecanismo | Uso |
|-----------|-----|
| **Tool use com `input_schema`** + `tool_choice` forçado | Extração/classificação com JSON válido |
| **Structured outputs** (JSON schema, quando disponível) | Garantia de conformidade ao schema |
| **Prefill** da resposta (`{`) | Forçar começo JSON em modelos/versões que suportam |
| **Validação no cliente** (Pydantic/Zod) + retry com erro | Sempre, pois schema ≠ correção semântica |

Schema garante **forma**, não **verdade**. Valores de negócio ainda precisam de validação de domínio.

### Outras técnicas úteis

| Técnica | Efeito |
|---------|--------|
| XML tags | Separa instrução, dados, exemplos |
| Role/persona | Ajusta tom/domínio |
| Prompt chaining | Quebrar em passos com validação entre eles |
| Citar antes de responder (quote extraction) | Reduz alucinação em documentos longos |
| Permitir "não sei" | Reduz invenção |

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| Few-shot para resolver falta de conhecimento | Retrieval/contexto |
| Thinking em tarefa trivial | Desperdício; zero-shot basta |
| CoT para corrigir cálculo | Tool/código |
| Exemplos todos iguais/parecidos | Reduz generalização; diversificar |
| "JSON válido = resposta correta" | Validar semântica |
| Extended thinking com `budget_tokens` ≥ `max_tokens` | Inválido; `max_tokens` deve exceder |
| Perder blocos thinking em tool loop | Devolver o bloco assinado nas chamadas seguintes |
| Pedir CoT e também parsear a resposta como JSON puro | Separar raciocínio da saída estruturada |

## Exemplo corporativo

**Operadora de saúde — triagem de reembolsos.**

| Etapa | Problema | Técnica |
|-------|----------|---------|
| Classificar tipo de despesa (10 classes) | Fronteira entre "consulta" e "procedimento" inconsistente | **Few-shot** com 6 exemplos bordas |
| Extrair CPF/valor/data/CID | Parser exige JSON | **Tool com schema** + validação Pydantic |
| Detectar divergência complexa entre laudo e código TUSS | Raciocínio multi-passo | **Extended thinking** (budget moderado) apenas nos casos sinalizados |
| Somar valores glosados | Aritmética | **Código** |

## Snippet de código

Structured output via tool forçada (Python):

```python
tools = [{
    "name": "record_expense",
    "description": "Registra despesa classificada.",
    "input_schema": {
        "type": "object",
        "properties": {
            "category": {"type": "string", "enum": ["consulta", "exame", "procedimento", "internacao"]},
            "amount_brl": {"type": "number"},
            "date": {"type": "string", "format": "date"},
        },
        "required": ["category", "amount_brl", "date"],
    },
}]
resp = client.messages.create(
    model="claude-haiku-4-5", max_tokens=300,
    tools=tools, tool_choice={"type": "tool", "name": "record_expense"},
    messages=[{"role": "user", "content": nota_fiscal_texto}],
)
data = next(b.input for b in resp.content if b.type == "tool_use")
ExpenseModel.model_validate(data)   # validação semântica no cliente
```

Extended thinking apenas onde precisa (TypeScript):

```ts
const r = await client.messages.create({
  model: "claude-sonnet-4-5",
  max_tokens: 8000,                         // > budget_tokens
  thinking: { type: "enabled", budget_tokens: 4000 },
  messages: [{ role: "user", content: divergenciaLaudoTuss }],
});
```

Few-shot em tags (prompt):

```text
Classifique a despesa. Responda só com a categoria.

<example><despesa>Retorno com cardiologista</despesa><categoria>consulta</categoria></example>
<example><despesa>Biópsia de pele em consultório</despesa><categoria>procedimento</categoria></example>
<example><despesa>Hemograma completo</despesa><categoria>exame</categoria></example>
```

## Checklist

- [ ] Identifiquei o padrão de falha antes de escolher técnica
- [ ] Zero-shot primeiro; few-shot só com evidência de inconsistência
- [ ] Few-shot com exemplos diversos e em tags
- [ ] Sei diferenciar CoT no prompt de extended thinking e seus custos
- [ ] `max_tokens` > `budget_tokens`; thinking só em tarefas difíceis
- [ ] Structured output + validação semântica
- [ ] Aritmética e fatos fora do modelo (código/retrieval)

## Ver também

- [2.2](./22-diagnostico-system-prompt.md) · [ESTUDO.md](./ESTUDO.md) · [2.4](./24-contexto-tokens.md)
- Reasoning effort: [2.6](./26-reasoning-lifecycle.md)
- Tools/schema (D3): [`../../03-integration/`](../../03-integration/)
