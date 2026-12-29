-- Caso que depende de ação humana (aprovação HITL ou execução do refund pelo lead) não é RESOLVED.
-- Não terminal: pode voltar a IN_PROCESS quando o caso for retomado.
-- ADD VALUE não roda dentro de transação em Postgres < 12; o lab usa 16+.
ALTER TYPE email_attendance_status ADD VALUE IF NOT EXISTS 'AWAITING_APPROVAL' AFTER 'IN_PROCESS';
