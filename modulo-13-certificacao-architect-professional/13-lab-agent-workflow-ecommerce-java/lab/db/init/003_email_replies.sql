-- Respostas vinculadas ao e-mail inicial (emails.id)
CREATE TABLE email_replies (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  email_id    UUID NOT NULL REFERENCES emails (id) ON DELETE CASCADE,
  content     TEXT NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_email_replies_email_id ON email_replies (email_id);

CREATE OR REPLACE FUNCTION set_email_replies_updated_at()
RETURNS TRIGGER AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_email_replies_updated_at
  BEFORE UPDATE ON email_replies
  FOR EACH ROW
  EXECUTE PROCEDURE set_email_replies_updated_at();
