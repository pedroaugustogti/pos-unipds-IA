-- Execução automática do reembolso depois da aprovação.
-- order_ref: pedido como chegou ao process_refund (mesmo texto do hash dos argumentos).
-- claimant_email: e-mail do cliente, obrigatório para reexecutar o process_refund (o token não o carrega).
-- execution_status: NOT_EXECUTED (aguarda), WAITING_PAYMENT (pagamento ainda não capturado), EXECUTED, FAILED.
-- Aplicar no banco do inbox:
--   docker exec -i lab-inbox-postgres psql -v ON_ERROR_STOP=1 -U lab -d ecommerce_inbox < infra/db/init/015_refund_approval_execution.sql
ALTER TABLE refund_approval_requests
  ADD COLUMN IF NOT EXISTS order_ref TEXT,
  ADD COLUMN IF NOT EXISTS claimant_email TEXT,
  ADD COLUMN IF NOT EXISTS execution_status TEXT NOT NULL DEFAULT 'NOT_EXECUTED'
    CHECK (execution_status IN ('NOT_EXECUTED', 'WAITING_PAYMENT', 'EXECUTED', 'FAILED')),
  ADD COLUMN IF NOT EXISTS execution_detail TEXT,
  ADD COLUMN IF NOT EXISTS refund_id TEXT,
  ADD COLUMN IF NOT EXISTS executed_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS refund_approval_requests_exec_idx
  ON refund_approval_requests (status, execution_status);
