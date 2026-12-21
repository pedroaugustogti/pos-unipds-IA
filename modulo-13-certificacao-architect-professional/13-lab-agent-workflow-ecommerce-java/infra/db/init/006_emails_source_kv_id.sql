-- Dedupe sync Cloudflare KV → emails
ALTER TABLE emails
  ADD COLUMN IF NOT EXISTS source_kv_id TEXT;

CREATE UNIQUE INDEX IF NOT EXISTS uq_emails_source_kv_id
  ON emails (source_kv_id)
  WHERE source_kv_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS email_triage_runs (
  id          BIGSERIAL PRIMARY KEY,
  email_id    UUID NOT NULL REFERENCES emails (id) ON DELETE CASCADE,
  brief       JSONB NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_email_triage_runs_email_id
  ON email_triage_runs (email_id);
