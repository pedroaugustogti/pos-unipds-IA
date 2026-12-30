-- Resumo do motivo do cliente (extraído do histórico de e-mails do caso), mostrado ao aprovador.
-- Opcional: solicitações antigas ficam NULL e o e-mail usa só o rótulo do código do motivo.
ALTER TABLE refund_approval_requests ADD COLUMN IF NOT EXISTS reason_summary TEXT;
