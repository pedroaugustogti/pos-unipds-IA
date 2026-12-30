-- Liga a solicitação de reembolso ao e-mail de entrada que a originou, para o consumer fechar o caso
-- quando o reembolso for executado. Opcional: solicitações antigas ficam NULL.
ALTER TABLE refund_approval_requests ADD COLUMN IF NOT EXISTS email_id UUID;
CREATE INDEX IF NOT EXISTS refund_approval_requests_email_idx ON refund_approval_requests (email_id);
