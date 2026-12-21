#!/usr/bin/env bash
# Aplica db/apply.sh (obs + role claude_ro) e define PG_RO_URL / PG_RO_OBS_URL no ambiente do usuário.
# Senha: reutiliza a já gravada nas URLs do usuário (Windows) ou gera uma nova (não grava em arquivo no repo).
#
# Uso (Git Bash, raiz do repo):
#   bash db/setup-claude-ro.sh
set -euo pipefail

DB_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$DB_DIR/.." && pwd)"
if [[ -f "$ROOT/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT/.env"
  set +a
fi
INBOX_PG_PORT="${POSTGRES_PORT:-5440}"
CONTAINER="${PG_CONTAINER:-lab-inbox-postgres}"
CORRELATION_ID="db-setup-claude-ro-$(date -u +%Y%m%dT%H%M%SZ)-$$"

log() {
  printf '{"ts":"%s","level":"info","service":"db-setup-claude-ro","phase":"%s","correlationId":"%s","msg":"%s"}\n' \
    "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$1" "$CORRELATION_ID" "$2"
}

win_user_env_get() {
  local name="$1"
  if command -v powershell.exe >/dev/null 2>&1; then
    powershell.exe -NoProfile -Command "[Environment]::GetEnvironmentVariable('$name', 'User')" 2>/dev/null | tr -d '\r\n'
  fi
}

win_user_env_set() {
  local name="$1" value="$2"
  if ! command -v powershell.exe >/dev/null 2>&1; then
    log "env" "powershell.exe ausente; defina $name manualmente"
    return 1
  fi
  local esc="${value//\'/\'\'}"
  powershell.exe -NoProfile -Command "[Environment]::SetEnvironmentVariable('$name', '$esc', 'User')"
}

password_from_url() {
  local url="$1"
  [[ "$url" =~ ^postgres://claude_ro:([^@]+)@localhost:${INBOX_PG_PORT}/(ecommerce_inbox|ecommerce_obs)/?$ ]] || return 1
  printf '%s' "${BASH_REMATCH[1]}"
}

new_url_safe_password() {
  LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 24
}

docker inspect -f '{{.State.Health.Status}}' "$CONTAINER" >/dev/null 2>&1 || {
  echo "container $CONTAINER não encontrado; suba com: docker compose up -d postgres" >&2
  exit 1
}

password=""
for var in PG_RO_URL PG_RO_OBS_URL; do
  url="$(win_user_env_get "$var")"
  if pw="$(password_from_url "$url")"; then
    password="$pw"
    break
  fi
done
if [[ -z "$password" ]]; then
  password="$(new_url_safe_password)"
  log "password" "gerada (não persistida em arquivo)"
else
  log "password" "reutilizada das variáveis PG_RO_* do usuário"
fi

export CLAUDE_RO_PASSWORD="$password"
log "apply" "db/apply.sh"
bash "$DB_DIR/apply.sh"

inbox_url="postgres://claude_ro:${password}@localhost:${INBOX_PG_PORT}/ecommerce_inbox"
obs_url="postgres://claude_ro:${password}@localhost:${INBOX_PG_PORT}/ecommerce_obs"

for pair in "PG_RO_URL:${inbox_url}:ecommerce_inbox" "PG_RO_OBS_URL:${obs_url}:ecommerce_obs"; do
  name="${pair%%:*}"
  rest="${pair#*:}"
  value="${rest%:*}"
  label="${rest##*:}"
  prev="$(win_user_env_get "$name")"
  if [[ "$prev" == "$value" ]]; then
    log "env" "$name já OK ($label)"
  else
    win_user_env_set "$name" "$value"
    log "env" "$name atualizada ($label)"
  fi
done

export PG_RO_URL="$inbox_url"
export PG_RO_OBS_URL="$obs_url"

log "test" "conexão claude_ro (inbox + obs)"
(
  cd "$ROOT"
  node --input-type=module -e '
import pg from "pg";
for (const [label, url] of [
  ["inbox", process.env.PG_RO_URL],
  ["obs", process.env.PG_RO_OBS_URL],
]) {
  const c = new pg.Client({ connectionString: url });
  await c.connect();
  await c.query("SELECT 1");
  await c.end();
  console.log("conexão claude_ro OK (" + label + ")");
}
'
)

log "done" "reinicie o Claude Code para MCPs enxergarem PG_RO_URL e PG_RO_OBS_URL"