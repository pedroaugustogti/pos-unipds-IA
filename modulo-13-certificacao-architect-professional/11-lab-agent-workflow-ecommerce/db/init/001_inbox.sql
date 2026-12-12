-- Inbox relacional (migração a partir de data/inbox/*.eml)
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TYPE inbox_intent AS ENUM ('refund', 'payment_status', 'other');
CREATE TYPE inbox_status AS ENUM (
  'pending',
  'processing',
  'awaiting_hitl',
  'resolved',
  'rejected'
);

CREATE TABLE inbox_messages (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  source_filename TEXT UNIQUE,
  message_id      TEXT,
  from_addr       TEXT NOT NULL,
  to_addr         TEXT,
  subject         TEXT,
  body_text       TEXT,
  preview         TEXT,
  raw_eml         BYTEA NOT NULL,
  intent          inbox_intent NOT NULL DEFAULT 'other',
  order_id        TEXT,
  customer_id     TEXT,
  status          inbox_status NOT NULL DEFAULT 'pending',
  received_at     TIMESTAMPTZ,
  ingested_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT inbox_messages_message_id_unique UNIQUE (message_id)
);

CREATE INDEX idx_inbox_messages_status ON inbox_messages (status);
CREATE INDEX idx_inbox_messages_intent ON inbox_messages (intent);
CREATE INDEX idx_inbox_messages_order_id ON inbox_messages (order_id);

CREATE TABLE inbox_events (
  id          BIGSERIAL PRIMARY KEY,
  message_id  UUID NOT NULL REFERENCES inbox_messages (id) ON DELETE CASCADE,
  event_type  TEXT NOT NULL,
  topic       TEXT,
  payload     JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_inbox_events_message_id ON inbox_events (message_id);

CREATE OR REPLACE FUNCTION set_inbox_updated_at()
RETURNS TRIGGER AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_inbox_messages_updated_at
  BEFORE UPDATE ON inbox_messages
  FOR EACH ROW
  EXECUTE PROCEDURE set_inbox_updated_at();
