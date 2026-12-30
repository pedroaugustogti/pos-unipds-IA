-- Aprovação de reembolso acima do limite, versão com token assinado (substitui o desenho do 012).
-- As tabelas refund_approval_* foram criadas nesta mesma tarefa e não têm dado de produção; por isso são
-- recriadas. Não há prazo de expiração em token nem em solicitação.
-- Guardado só hash: token (SHA-256), destinatário (SHA-256 do e-mail normalizado) e argumentos.
-- Aplicar no banco do inbox:
--   docker exec -i lab-inbox-postgres psql -v ON_ERROR_STOP=1 -U lab -d ecommerce_inbox < infra/db/init/013_refund_approval_signed.sql
DROP TABLE IF EXISTS refund_approval_events;
DROP TABLE IF EXISTS refund_approval_tokens;
DROP TABLE IF EXISTS refund_approval_requests;

CREATE TABLE refund_approval_requests (
  id            UUID PRIMARY KEY,
  order_number  TEXT        NOT NULL,
  amount_cents  BIGINT      NOT NULL CHECK (amount_cents > 0),
  currency      CHAR(3)     NOT NULL,
  reason_id     TEXT        NOT NULL,
  args_hash     CHAR(64)    NOT NULL,
  status        TEXT        NOT NULL
                CHECK (status IN ('PENDING', 'NOTIFIED', 'APPROVED', 'REJECTED', 'CONSUMED')),
  summary_json  TEXT        NOT NULL,
  requested_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  decided_by    TEXT,
  decided_at    TIMESTAMPTZ,
  consumed_at   TIMESTAMPTZ,
  notify_error  TEXT
);
CREATE INDEX refund_approval_requests_args_idx ON refund_approval_requests (args_hash, status);

CREATE TABLE refund_approval_tokens (
  id               UUID PRIMARY KEY,
  request_id       UUID        NOT NULL REFERENCES refund_approval_requests (id),
  action           TEXT        NOT NULL CHECK (action IN ('APPROVE', 'REJECT')),
  recipient_hash   CHAR(64)    NOT NULL,
  token_hash       CHAR(64)    NOT NULL UNIQUE,
  sent_message_id  TEXT,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  used_at          TIMESTAMPTZ
);
CREATE INDEX refund_approval_tokens_request_idx ON refund_approval_tokens (request_id);

-- Trilha de cada tentativa (visualização, confirmação, recusa de token, pagamento não capturado etc.).
CREATE TABLE refund_approval_events (
  id           BIGSERIAL PRIMARY KEY,
  request_id   UUID        REFERENCES refund_approval_requests (id),
  at           TIMESTAMPTZ NOT NULL DEFAULT now(),
  action       TEXT        NOT NULL,
  outcome      TEXT        NOT NULL,
  actor        TEXT,
  client_ip    TEXT,
  forwarded_for TEXT,
  user_agent   TEXT,
  detail       TEXT
);
CREATE INDEX refund_approval_events_request_idx ON refund_approval_events (request_id, at);
