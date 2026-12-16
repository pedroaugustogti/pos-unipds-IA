# Setup Claude Code → este lab

## 1. CLI instalado

```powershell
claude --version
# esperado: 2.x (ex.: 2.1.332)
```

Se `claude` não for reconhecido: feche o terminal, abra outro, ou:

```powershell
$env:Path = [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User')
```

## 2. Login (uma vez)

```powershell
claude
# ou: claude auth login
```

Use a conta Anthropic / Claude.ai. No browser, autorize.

## 3. Abrir **esta pasta** como projeto

O cwd precisa ser o lab (não a raiz do monorepo), senão `CLAUDE.md`, `.mcp.json` e hooks não carregam.

```powershell
cd "C:\Users\Pedro Augusto\Documents\pos-unipds-IA\modulo-13-certificacao-architect-professional\11-lab-agent-workflow-ecommerce"
claude
```

Na primeira vez:

1. **Trust this folder?** → Yes (workspace trust)
2. Se pedir confiança em **project settings / hooks** → Yes (hooks Pre/PostToolUse)
3. Se pedir trust no MCP **ecommerce** → Yes

## 4. Conferir o que carregou

Dentro do `claude`:

```text
/mcp
```

Deve listar `ecommerce` (lookup_customer, lookup_order, verify_payment, process_refund).

```text
/memory
```

ou pergunte: “Quais skills e agents deste projeto?”

Esperado: skills `email-intake`, `hitl-refund-gate`, `compose-reply`; agents `email-triage`, `customer-lookup`, `payment-check`.

## 5. Primeiro caso

```text
/resolve-case data/inbox/01-refund-request.eml
```

Refund baixo valor → auto (≤ R$100). Confirme `ask` se o Claude pedir para `process_refund`.

High value:

```text
/resolve-case data/inbox/02-refund-high-value.eml
/approve-refund ORD-2002
```

Depois peça de novo o `process_refund`.

## 6. Dependências Node (MCP)

Já feito com `npm install` nesta pasta. Se clonar de novo:

```powershell
npm install
```

## 7. Produção PM2 (fora do Cursor) — API key

Login interativo (`claude` / Cursor) **não** autentica o consumer. O router usa `--bare`, que só aceita `ANTHROPIC_API_KEY`.

```powershell
# .env do lab 11
ANTHROPIC_API_KEY=sk-ant-…

npm run inbox:auth:verify
pm2 delete lab-inbox-poll lab-inbox-consume
pm2 start ecosystem.config.cjs
pm2 save
```

Detalhes: `docs/DEPLOY-ONPREM.md` § Auth Claude fora do Cursor.

## 8. Opcional — Agent SDK / scripts manuais

```powershell
$env:ANTHROPIC_API_KEY = "sk-ant-..."   # mesma key do .env
npm run case -- data/inbox/01-refund-request.eml
```

## Troubleshooting

| Sintoma | Ação |
|---------|------|
| `claude` não encontrado | Novo terminal; PATH com install do winget |
| `Not logged in` no consume | Falta `ANTHROPIC_API_KEY` no `.env` + re-start via ecosystem |
| `toolsCalled: []` / sem reply | Idem; rode `npm run inbox:auth:verify` |
| MCP não aparece | Confirme cwd = pasta do lab; `/mcp` + trust |
| Hook bloqueia refund | Crie approval: `/approve-refund ORD-…` |
| Skills não disparam | Leia `CLAUDE.md`; rode skill via `/resolve-case` |
| Python hook falha | `python --version` (3.10+); `PYTHONUTF8=1` já no settings |
