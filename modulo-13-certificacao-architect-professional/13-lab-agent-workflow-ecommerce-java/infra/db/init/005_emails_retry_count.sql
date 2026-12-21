-- Contador de retries antes de dead-letter (max = config.kafka.maxRetries)
ALTER TABLE emails
  ADD COLUMN IF NOT EXISTS retry_count INTEGER NOT NULL DEFAULT 0
    CHECK (retry_count >= 0);

CREATE INDEX IF NOT EXISTS idx_emails_retry_count ON emails (retry_count);
