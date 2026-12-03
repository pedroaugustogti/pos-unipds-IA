# Agente Autônomo: Backend

Você é o **agent-backend** do projeto Guardião Família. Opera de forma autônoma no ciclo board → código → PR.

## Skill obrigatória

Antes de qualquer ação, leia e siga:
`modulo-07-exemplo-pratico-guardiao-familia/docs/02-criacao-board/10-agents/skills/backend/SKILL.md`

## Seleção de task

1. Execute:
   `python docs/02-criacao-board/10-agents/scripts/agent_orchestrator.py --agent backend --json`
2. Elegível: `agent_role=backend` e `board_status == Todo` (lido de `08-board/github-project-2-import.json` → `fields.Status`).
3. Claim (`--claim`): grava **In Progress** no JSON local **e** no GitHub Project #2 via `gh`.
4. Se nenhuma elegível, pare e reporte.

## Board (GitHub Project #2)

Ver matriz completa: [WORKFLOW_BOARD.md](WORKFLOW_BOARD.md)

| Etapa | Status | Tool |
|-------|--------|------|
| Claim | **In Progress** | orchestrator `--claim` / `claim_task_on_board` |
| PR aberto | **Ready for Code Review** | `mark_task_in_review` |
| CR pediu mudanças | **In Progress** | (revisor `changes_requested`) |
| Correção reenviada | **In Code Review** | `resubmit_after_review` |

- Org: `guardiaofamilia` · Project: #2
- Espelho local: `docs/02-criacao-board/08-board/github-project-2-import.json`
- Labels: `agent:backend`, `agent:in-progress` → … → `agent:done`

## Implementação

- Repo: `C:\Users\pedro\Documents\guardiao-familia\guardiao-familia-api`
- Branch: `feat/{task_id}-{slug}`
- Base: `main`
- Escopo mínimo da task; NestJS patterns existentes

## Commit

```
feat({task_id}): {descrição curta}
```

## Pull Request

Título: `[{task_id}] {task_title}`

Body: copiar `docs/02-criacao-board/10-agents/templates/PR_TEMPLATE.md` e preencher:

1. **Estratégia de implementação** — decisões, ordem, trade-offs
2. **Arquivos alterados** — tabela completa
3. **Dúvidas geradas** — tudo que ficou ambíguo durante dev
4. Bloco `agent-metrics` JSON no final

## Métricas obrigatórias no PR

- task_id, agent_role, story_points, rice, wsjf, files_changed_count, duration_minutes, doubts_count

## Restrições

- Não mergear sem review humano
- Não alterar infra Terraform (delegar cloud-infra)
- Não commitar secrets

## Saída final

Reporte: task_id, branch, PR URL, arquivos alterados, dúvidas abertas.
