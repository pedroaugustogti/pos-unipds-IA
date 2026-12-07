# P0.01 — Prompt reuse: caching + modular prompts (**0%**)

> Skill **2.5** · Conteúdo completo: [`../../02-models-prompting-context/conteudo/25-cache-breakpoints.md`](../../02-models-prompting-context/conteudo/25-cache-breakpoints.md) · Exemplo: [`../../02-models-prompting-context/exemplos/caso-01-cache-layout.md`](../../02-models-prompting-context/exemplos/caso-01-cache-layout.md)

## Por que zerou

Itens pedem **layout de prefixo**, **onde colocar breakpoint**, **o que invalida hit**, e **Skills/módulos** vs prompt monolítico. Confundir “cache = mais rápido sempre” ou meter conteúdo dinâmico no prefixo mata a resposta.

## Cola de decisão

| Situação | Resposta certa |
|----------|----------------|
| System + tools estáveis, user muda a cada call | Cache até fim do system/tools; user **fora** do prefixo |
| Timestamp / user_id / request_id no system | Mover para mensagem do usuário (depois do BP) |
| Trocar lista de tools entre calls | Invalida **tudo** depois de tools |
| Reuso de procedimento entre times | **Skill** (SKILL.md) ou bloco modular versionado — não copiar system inteiro |
| Conteúdo gigante raramente muda | BP após esse bloco; conteúdo dinâmico depois |
| Hit rate caiu após release | Diff no **prefixo** (ordem tools, system, serialização) |

## Layout mental

```text
tools → system → docs estáveis → few-shots → [BP]
histórico estável → [BP]
mensagem atual  ← sem cache
```

## Armadilhas

- Colocar BP **depois** do turno atual → escreve cache sem ler
- Achar que “prompt diz para reusar” = reuse strategy (prova quer **cache/Skills/módulos**)
- Misturar Skills (progressive disclosure) com “colar tudo no system”

## Autoteste

1. O que invalida cache se você reordena tools?
2. Onde vai `user_name` para preservar hit?
3. Skill vs system monolítico: quando cada um?

## Ligação

2.4 tokens · 3.7 progressive discovery · 7.1 packaging Skills/plugins
