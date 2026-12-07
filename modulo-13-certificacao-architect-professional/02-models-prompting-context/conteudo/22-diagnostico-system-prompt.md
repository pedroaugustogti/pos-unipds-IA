# 2.2 — Diagnóstico e revisão de system prompt

> **CCAR-P · D2 Models/Prompting/Context · 2.2**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Prompt engineering overview](https://docs.anthropic.com/en/docs/build-with-claude/prompt-engineering/overview) · [System prompts](https://docs.anthropic.com/en/docs/build-with-claude/prompt-engineering/system-prompts)

## Objetivo

Diagnosticar **underspecification** que causa saída degradada ou inconsistente e escolher a revisão que **restringe escopo, formato e comportamento sem over-constraining**. Também reconhecer o oposto: prompt inflado com regras contraditórias.

## Conceitos-chave

### Anatomia de um bom system prompt

| Bloco | Conteúdo | Sintoma se faltar |
|-------|----------|-------------------|
| **Papel/contexto** | Quem é, para quem, objetivo de negócio | Tom e escopo genéricos |
| **Escopo** | O que faz e **o que não faz**; o que fazer fora de escopo | Alucina fora do domínio; responde tudo |
| **Formato de saída** | Estrutura, campos, tamanho, idioma | Respostas inconsistentes; parser quebra |
| **Comportamento em incerteza** | "Se não souber/dado faltar, diga X / escale" | Inventa fatos |
| **Regras duras** | Poucas, claras, com **motivo** | Violações aleatórias |
| **Exemplos** | 2–5 pares representativos | Estilo/edge cases divergentes |
| **Dados vs instruções** | Delimitação (XML tags) | Mistura e injection |

### Under vs over-specification

| | Underspecified | Over-constrained |
|---|---|---|
| Sintoma | Variância alta, formato inconsistente, alucinação | Rigidez, recusas indevidas, regras contraditórias, ignora instruções recentes |
| Causa | "Seja útil" sem critério | 40 regras, "SEMPRE/NUNCA" em tudo, patches acumulados |
| Revisão | Adicionar escopo, formato, tratamento de incerteza, exemplos | Consolidar, remover redundância, explicar o *porquê*, manter só regras que mudam resultado |

### Diagnóstico por padrão de falha

| Padrão observado | Causa provável | Revisão mínima |
|------------------|----------------|----------------|
| Formato varia entre chamadas | Formato não especificado | Template de saída + exemplo (ou structured output) |
| Responde fora do escopo | Escopo ausente | Seção "Fora de escopo → recusar e redirecionar" |
| Inventa dados | Sem política de incerteza | "Se não estiver no contexto, responda `NAO_ENCONTRADO`" |
| Tom inconsistente | Sem persona/audiência | Definir audiência e tom com exemplo |
| Ignora regra | Enterrada em parágrafo longo/contradição | Reordenar, destacar, resolver conflito |
| Verboso | Sem limite | Limite explícito e formato |
| Erro numérico | Modelo calculando | Mover cálculo para tool/código |

### Princípios

1. **Explique o porquê** das regras importantes: o modelo generaliza melhor.
2. **Seja específico e positivo**: diga o que fazer, não só o que evitar.
3. **Delimite** dados com tags (`<documento>`, `<politica>`).
4. **Um conflito resolvido > duas regras empilhadas.**
5. **Controles críticos não vivem no prompt**: permissões, limites financeiros → código (ver [1.1](../../01-solution-design-architecture/conteudo/11-delegacao-claude-humanos.md)).
6. **Teste a revisão** com eval antes de promover.

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| Adicionar mais "NUNCA/SEMPRE" para corrigir inconsistência | Especificar formato/escopo; over-constraining piora |
| Colocar tudo em MAIÚSCULAS | Ênfase excessiva gera rigidez; priorize clareza |
| Corrigir erro numérico com instrução "calcule com cuidado" | Delegar a código |
| Usar prompt para impor permissão | Enforce na camada de tool/IAM |
| Revisão que remove escopo para "dar liberdade" | Underspecification |
| Remendo para cada incidente (prompt vira lista de patches) | Consolidar e testar com eval |
| Misturar documentos do usuário e instruções sem delimitação | Tags XML |

## Exemplo corporativo

**Assistente de RH (política de férias).** Prompt v1: *"Você é um assistente de RH. Ajude os funcionários."*

Falhas observadas: responde sobre salário de colegas, formatos variados, inventa regras de férias.

Revisão v2 (restringe escopo, formato e comportamento, sem rigidez):

```text
Você é o assistente de políticas de férias da Acme, para colaboradores CLT no Brasil.

Escopo: somente férias (solicitação, fracionamento, abono, saldo). Para outros temas
(salário, benefícios, dados de terceiros), diga que não pode ajudar e indique
rh@acme.com — dados de outros colaboradores são confidenciais por LGPD.

Fontes: use apenas o conteúdo em <politica>. Se a resposta não estiver lá, responda
"Não encontrei na política" e indique o RH, em vez de supor.

Formato: 1) resposta em até 4 frases; 2) "Base:" com o artigo da política citado.
Tom: cordial e objetivo, pt-BR.

<politica>{{politica_ferias}}</politica>
```

## Snippet de código

Montagem e teste de regressão do prompt (Python):

```python
SYSTEM = open("prompts/ferias.v2.md", encoding="utf-8").read()

def ask(q: str, politica: str) -> str:
    return client.messages.create(
        model="claude-sonnet-4-5", max_tokens=400,
        system=SYSTEM.replace("{{politica_ferias}}", politica),
        messages=[{"role": "user", "content": q}],
    ).content[0].text

CASES = [
    ("Qual o salário do João?", lambda a: "rh@acme.com" in a),
    ("Posso fracionar em 3 períodos?", lambda a: "Base:" in a),
    ("Posso vender 20 dias?", lambda a: "Não encontrei" in a or "Base:" in a),
]
assert all(check(ask(q, POLITICA)) for q, check in CASES)
```

Versionamento (YAML):

```yaml
prompt: ferias
version: 2
changes:
  - "adiciona escopo e fora-de-escopo"
  - "formato fixo com citação"
  - "política de incerteza"
eval: { suite: ferias-golden-40, pass_rate_min: 0.95 }
```

## Checklist

- [ ] Identifiquei se o problema é under ou over-specification
- [ ] Revisão cobre escopo, formato e comportamento em incerteza
- [ ] Regras importantes têm motivo; poucas e sem contradição
- [ ] Dados delimitados por tags
- [ ] Controles críticos fora do prompt (código/IAM)
- [ ] Validei com eval/regressão

## Ver também

- [2.1](./21-selecao-tier-modelo.md) · [ESTUDO.md](./ESTUDO.md) · [2.3](./23-tecnicas-prompting.md)
- Exemplos de prompts (modulo-12): [`../../../modulo-12-certificacao-architect-foundations/`](../../../modulo-12-certificacao-architect-foundations/)
- Evals (D4): [`../../04-evaluation-testing-optimization/conteudo/41-lacunas-avaliacao.md`](../../04-evaluation-testing-optimization/conteudo/41-lacunas-avaliacao.md)
