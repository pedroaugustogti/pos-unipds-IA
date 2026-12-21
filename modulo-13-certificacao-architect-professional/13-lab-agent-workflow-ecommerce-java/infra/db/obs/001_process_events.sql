-- Aplicar em ecommerce_obs (DB de observabilidade)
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
