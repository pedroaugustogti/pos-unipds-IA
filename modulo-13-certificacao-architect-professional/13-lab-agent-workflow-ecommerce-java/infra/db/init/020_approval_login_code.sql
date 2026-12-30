-- Código de 6 dígitos para entrar na página de aprovação (substitui usuário e senha). Guarda só o HMAC do
-- código, nunca o código. Uso único (used_at), expira em expires_at, bloqueia após N erros (attempts).
CREATE TABLE IF NOT EXISTS approval_login_codes (
  id          UUID        PRIMARY KEY,
  code_hash   CHAR(64)    NOT NULL,
  attempts    INTEGER     NOT NULL DEFAULT 0,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at  TIMESTAMPTZ NOT NULL,
  used_at     TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS approval_login_codes_created_idx ON approval_login_codes (created_at);
