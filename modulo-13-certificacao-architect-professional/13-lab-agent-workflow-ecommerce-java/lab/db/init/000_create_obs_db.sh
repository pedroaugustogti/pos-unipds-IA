#!/bin/bash
# Cria DB dedicado de observabilidade (roda só no first boot do volume)
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
SELECT 'CREATE DATABASE ecommerce_obs'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'ecommerce_obs')\gexec
EOSQL

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname ecommerce_obs <<-EOSQL
CREATE TABLE IF NOT EXISTS process_events (
  id           BIGSERIAL PRIMARY KEY,
  email_id     UUID,
  ts           TIMESTAMPTZ NOT NULL DEFAULT now(),
  service      TEXT NOT NULL,
  phase        TEXT NOT NULL,
  level        TEXT NOT NULL DEFAULT 'info',
  duration_ms  INTEGER,
  correlation_id TEXT,
  payload      JSONB NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX IF NOT EXISTS idx_process_events_email_ts
  ON process_events (email_id, ts ASC);

CREATE INDEX IF NOT EXISTS idx_process_events_phase
  ON process_events (phase);

CREATE INDEX IF NOT EXISTS idx_process_events_ts
  ON process_events (ts DESC);
EOSQL

echo "ecommerce_obs.process_events ready"
