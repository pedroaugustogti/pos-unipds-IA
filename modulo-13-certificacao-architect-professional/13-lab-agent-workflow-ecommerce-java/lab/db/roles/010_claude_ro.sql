-- Role somente leitura do MCP postgres_ro. Idempotente (cria ou troca a senha).
-- Conectar no banco "postgres". Requer a variável psql claude_ro_password,
-- que o db/apply.sh define a partir de CLAUDE_RO_PASSWORD ou de prompt em tempo de execução.
-- A senha nunca é gravada no repo.
SELECT 'CREATE ROLE claude_ro LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'claude_ro')
\gexec

SELECT format('ALTER ROLE claude_ro LOGIN PASSWORD %L', :'claude_ro_password')
\gexec
