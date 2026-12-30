-- Aviso padrão de "pagamento ainda não confirmado" enviado ao cliente quando uma aprovação de reembolso
-- espera pagamento capturado. Enviado uma vez por solicitação.
-- Aplicar no banco do inbox:
--   docker exec -i lab-inbox-postgres psql -v ON_ERROR_STOP=1 -U lab -d ecommerce_inbox < infra/db/init/016_refund_payment_notice.sql
ALTER TABLE refund_approval_requests ADD COLUMN IF NOT EXISTS payment_notice_sent_at TIMESTAMPTZ;
