-- Motivo opcional da recusa de reembolso, gravado com a decisão (o registro de cada tentativa também guarda o texto).
-- Aplicar no banco do inbox:
--   docker exec -i lab-inbox-postgres psql -v ON_ERROR_STOP=1 -U lab -d ecommerce_inbox < infra/db/init/014_refund_approval_reject_note.sql
ALTER TABLE refund_approval_requests ADD COLUMN IF NOT EXISTS decision_note TEXT;
