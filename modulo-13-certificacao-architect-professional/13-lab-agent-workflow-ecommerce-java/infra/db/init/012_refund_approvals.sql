-- Aprovação humana de reembolso acima de auto_max_cents (ver mapa do fluxo, seção 7).
-- Guarda só hashes: token (SHA-256) e args (SHA-256 de pedido|cliente|valor|moeda|motivo).
-- Nenhum e-mail de cliente em texto. Aplicar no banco do inbox: docker exec -i lab-inbox-postgres psql -v ON_ERROR_STOP=1 -U lab -d ecommerce_inbox < infra/db/init/012_refund_approvals.sql
CREATE TABLE IF NOT EXISTS refund_approval_requests (
  id              UUID PRIMARY KEY,
  order_number    TEXT        NOT NULL,
  amount_cents    BIGINT      NOT NULL CHECK (amount_cents > 0),
  currency        CHAR(3)     NOT NULL,
  reason_id       TEXT        NOT NULL,
  args_hash       CHAR(64)    NOT NULL,
  token_hash      CHAR(64)    NOT NULL,
  status          TEXT        NOT NULL
                  CHECK (status IN ('PENDING', 'NOTIFIED', 'APPROVED', 'REJECTED', 'CONSUMED')),
  requested_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at      TIMESTAMPTZ NOT NULL,
  decided_by      TEXT,
  decided_at      TIMESTAMPTZ,
  consumed_at     TIMESTAMPTZ,
  notify_message_id TEXT,
  notify_error    TEXT
);

CREATE INDEX IF NOT EXISTS refund_approval_requests_args_idx
  ON refund_approval_requests (args_hash, status, requested_at DESC);
