-- Idempotência de envio (substitui data/outbox/.idempotency-*.json)
CREATE TABLE IF NOT EXISTS email_send_idempotency (
  idempotency_key TEXT PRIMARY KEY,
  status          TEXT NOT NULL,
  template        TEXT,
  order_ref       TEXT,
  result          JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_email_send_idempotency_template
  ON email_send_idempotency (template);

CREATE INDEX IF NOT EXISTS idx_email_send_idempotency_created
  ON email_send_idempotency (created_at DESC);
