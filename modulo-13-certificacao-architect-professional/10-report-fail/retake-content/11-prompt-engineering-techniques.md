# P2.11 — Técnicas de prompt engineering (**50%**)

> Skill **2.3** · [`23-tecnicas-prompting.md`](../../02-models-prompting-context/conteudo/23-tecnicas-prompting.md)

## Cola — qual técnica

| Técnica | Quando usar |
|---------|-------------|
| **Zero-shot** | Tarefa clara, formato óbvio, baixo risco |
| **Few-shot** | Formato/edge cases; consistência de estilo |
| **Chain-of-thought / thinking** | Multi-passo, matemática, diagnóstico |
| **Decomposition** | Problema grande → subtarefas (ou subagentes) |
| **Self-check / critique** | Qualidade crítica; depois de gerar |
| **Structured output** | Contrato de API / parsing determinístico |

## Armadilhas

- Few-shot com exemplos **viesados** → bias no output  
- CoT em tarefa trivial → custo/latência sem ganho  
- Pedir “pense passo a passo” quando a superfície já tem thinking controlado — alinhar ao produto  

## Autoteste

1. Extração JSON estável → structured output ou few-shot?  
2. Roteamento simples de intent → zero-shot Haiku ou Opus+CoT?
