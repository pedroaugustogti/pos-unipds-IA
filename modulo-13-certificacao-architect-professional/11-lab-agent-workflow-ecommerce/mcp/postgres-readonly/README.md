# MCP Postgres somente leitura

Servidor `postgres_ro` (stdio) para auditoria de `inbox_messages`, `emails` e `process_events`.
Não substitui o MCP `ecommerce`: ele só lê, nunca escreve nem executa refund.

## Criar o role somente leitura (uma vez, como superusuário)

Troque `<SENHA>` por uma senha gerada localmente. Não grave a senha no repo.

```sql
CREATE ROLE claude_ro LOGIN PASSWORD '<SENHA>';
GRANT CONNECT ON DATABASE evershop TO claude_ro;
GRANT USAGE ON SCHEMA public TO claude_ro;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO claude_ro;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO claude_ro;
```

Para o banco `ecommerce_obs`, repita com `GRANT CONNECT` e `GRANT SELECT` nas tabelas de observabilidade.

## Variável de ambiente

Defina `PG_RO_URL` no ambiente do usuário (não no `.env` do projeto e não no `.mcp.json`):

```text
postgres://claude_ro:<SENHA>@localhost:5432/evershop
```

## Teste manual

```powershell
$env:PG_RO_URL = "postgres://claude_ro:<SENHA>@localhost:5432/evershop"
node mcp/postgres-readonly/server.mjs
```

O servidor só aceita uma instrução `SELECT` ou `WITH` por chamada, roda em `BEGIN READ ONLY`
e tem timeout de 5 s e limite de 200 linhas.
