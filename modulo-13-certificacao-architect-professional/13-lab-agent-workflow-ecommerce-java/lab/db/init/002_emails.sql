-- Tabela de atendimento de e-mails (status do caso)
CREATE TYPE email_attendance_status AS ENUM (
  'PENDING',
  'IN_PROCESS',
  'RESOLVED',
  'CANCELLED'
);

CREATE TABLE emails (
  id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  content    TEXT NOT NULL,
  status     email_attendance_status NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_emails_status ON emails (status);

CREATE OR REPLACE FUNCTION set_emails_updated_at()
RETURNS TRIGGER AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_emails_updated_at
  BEFORE UPDATE ON emails
  FOR EACH ROW
  EXECUTE PROCEDURE set_emails_updated_at();
