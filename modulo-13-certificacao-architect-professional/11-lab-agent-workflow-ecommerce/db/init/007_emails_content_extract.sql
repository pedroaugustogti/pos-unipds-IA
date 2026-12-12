-- Texto legível (Subject + body) separado do MIME cru em content
ALTER TABLE emails
  ADD COLUMN IF NOT EXISTS content_extract TEXT;

COMMENT ON COLUMN emails.content_extract IS
  'Subject + corpo legível extraído de content (MIME); usado no TriageBrief';
