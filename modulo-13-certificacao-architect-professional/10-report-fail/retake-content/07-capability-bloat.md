# P1.07 — Capability bloat em tools/agentes (**33%**)

> Skill **3.1** · [`31-least-privilege-tools.md`](../../03-integration/conteudo/31-least-privilege-tools.md)

## Cola — três alavancas

| Alavanca | Quando |
|----------|--------|
| **Remover** | Tool não necessária à tarefa do agente |
| **Restringir** | Precisa, mas escopo largo (`SELECT` only, path allowlist) |
| **Substituir** | Tool genérica/bloated → API estreita (`search` + `read_section`) |

## Sintomas de bloat

- Um tool com `action: read|write|delete|...`  
- Retorno sem paginação (dump HTML/tabela)  
- Sobreposição (`search_x` / `find_x` / `lookup_x`)  
- Subagente herda **todas** as tools do pai  
- Credencial admin para tarefa read-only  

## Enforcement (o que conta na prova)

| Camada | Enforceable? |
|--------|:------------:|
| Prompt “não use X” | ❌ |
| `tools=[...]` na API | ✅ |
| Host allow/deny / hooks | ✅ |
| `tools:` no subagente | ✅ (omitir = herda tudo) |

## Armadilhas

- Adicionar mais tools “por flexibilidade”  
- Achar que descrição longa no tool = segurança  

## Autoteste

1. Subagente revisor de PR: quais tools remover?  
2. Por que muitas tools degradam acurácia **e** segurança?
