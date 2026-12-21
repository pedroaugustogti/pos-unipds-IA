-- Rastreio de enfileiramento / consumo (Kafka)
ALTER TABLE emails
  ADD COLUMN IF NOT EXISTS queued BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS queued_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS consumed_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_emails_queued ON emails (queued)
  WHERE queued = FALSE;

CREATE INDEX IF NOT EXISTS idx_emails_queued_at ON emails (queued_at);
CREATE INDEX IF NOT EXISTS idx_emails_consumed_at ON emails (consumed_at);
