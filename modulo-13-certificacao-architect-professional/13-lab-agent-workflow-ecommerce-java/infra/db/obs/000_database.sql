-- Garante o banco de observabilidade ecommerce_obs. Idempotente.
-- Rodar conectado ao banco de manutenção "postgres".
SELECT 'CREATE DATABASE ecommerce_obs'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'ecommerce_obs')
\gexec
