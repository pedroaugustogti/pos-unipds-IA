-- GRANTs de leitura do claude_ro no banco de inbox. Idempotente.
-- Só SELECT: nenhuma permissão de escrita.
\connect ecommerce_inbox

GRANT CONNECT ON DATABASE ecommerce_inbox TO claude_ro;
GRANT USAGE ON SCHEMA public TO claude_ro;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO claude_ro;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO claude_ro;
