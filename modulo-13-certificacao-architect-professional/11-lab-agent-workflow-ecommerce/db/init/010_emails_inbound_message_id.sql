ALTER TABLE emails
  ADD COLUMN IF NOT EXISTS inbound_message_id TEXT;

COMMENT ON COLUMN emails.inbound_message_id IS 'Message-ID RFC5322 do inbound (reply In-Reply-To); sintético lab se .eml sem header';