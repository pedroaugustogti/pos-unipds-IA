-- Registro do aviso "pagamento não confirmado" por caso (email_id). A chave primária garante uma única reserva
-- por caso, mesmo com dois processamentos ou um reinício. Migração só aditiva: não altera linhas existentes.
CREATE TABLE IF NOT EXISTS payment_not_confirmed_notices (
  email_id     UUID PRIMARY KEY,
  order_number TEXT NOT NULL,
  claimed_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
