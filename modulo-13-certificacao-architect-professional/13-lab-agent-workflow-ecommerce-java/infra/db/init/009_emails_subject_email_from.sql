ALTER TABLE emails
  ADD COLUMN IF NOT EXISTS subject TEXT,
  ADD COLUMN IF NOT EXISTS email_from TEXT;

COMMENT ON COLUMN emails.subject IS 'Assunto RFC5322 do inbound';
COMMENT ON COLUMN emails.email_from IS 'From: endereço do remetente (lowercase)';