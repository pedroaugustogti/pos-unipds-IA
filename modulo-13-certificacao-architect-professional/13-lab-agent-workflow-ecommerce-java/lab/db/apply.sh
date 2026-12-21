#!/usr/bin/env bash
# Aplica no container lab-inbox-postgres os scripts de db/ que NÃO rodam pelo entrypoint do Docker.
# Idempotente: pode rodar várias vezes.
#
# db/init/ roda só no primeiro boot de um volume novo (entrypoint do Docker) e não é reaplicado aqui,
# porque os scripts 001-008 não são idempotentes. Use --with-init só em um banco vazio.
#
# Uso (Git Bash, a partir da raiz do repo):
#   bash db/apply.sh                      # obs + roles; pede a senha do claude_ro se ela não estiver no ambiente
#   CLAUDE_RO_PASSWORD=... bash db/apply.sh
#   bash db/apply.sh --skip-roles         # só obs
#   bash db/apply.sh --with-init          # só para banco vazio: roda também db/init/*.sql
set -euo pipefail

DB_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONTAINER="${PG_CONTAINER:-lab-inbox-postgres}"
CORRELATION_ID="db-apply-$(date -u +%Y%m%dT%H%M%SZ)-$$"
SKIP_ROLES=0
WITH_INIT=0

for arg in "$@"; do
  case "$arg" in
    --skip-roles) SKIP_ROLES=1 ;;
    --with-init) WITH_INIT=1 ;;
    *) echo "argumento desconhecido: $arg" >&2; exit 2 ;;
  esac
done

log() {
  # Log JSON por fase (padrão de engineering-standards)
  printf '{"ts":"%s","level":"info","service":"db-apply","phase":"%s","correlationId":"%s","msg":"%s"}\n' \
    "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$1" "$CORRELATION_ID" "$2"
}

# run_sql <banco> <arquivo> [-v var=valor]: executa o arquivo via stdin no psql do container
run_sql() {
  local db="$1" file="$2"
  docker exec -i "$CONTAINER" sh -c 'psql -v ON_ERROR_STOP=1 -q -U "$POSTGRES_USER" -d "$1"' _ "$db" < "$file"
}

# run_roles_sql <arquivo>: igual, mas passa claude_ro_password via env do container (nunca gravada em arquivo)
run_roles_sql() {
  local file="$1"
  docker exec -i -e CLAUDE_RO_PASSWORD="$CLAUDE_RO_PASSWORD" "$CONTAINER" \
    sh -c 'psql -v ON_ERROR_STOP=1 -q -v claude_ro_password="$CLAUDE_RO_PASSWORD" -U "$POSTGRES_USER" -d postgres' \
    < "$file"
}

docker inspect -f '{{.State.Health.Status}}' "$CONTAINER" >/dev/null 2>&1 || {
  echo "container $CONTAINER não encontrado; suba com: docker compose up -d postgres" >&2
  exit 1
}

if [[ "$WITH_INIT" -eq 1 ]]; then
  log "init" "aplicando db/init/*.sql em banco vazio"
  for f in "$DB_DIR"/init/*.sql; do
    log "init" "$(basename "$f")"
    run_sql ecommerce_inbox "$f"
  done
fi

log "obs_database" "garantindo ecommerce_obs"
run_sql postgres "$DB_DIR/obs/000_database.sql"

log "obs_schema" "process_events em ecommerce_obs"
run_sql ecommerce_obs "$DB_DIR/obs/001_process_events.sql"

if [[ "$SKIP_ROLES" -eq 0 ]]; then
  if [[ -z "${CLAUDE_RO_PASSWORD:-}" ]]; then
    if [[ -t 0 ]]; then
      read -rsp "Senha para o role claude_ro (não será gravada): " CLAUDE_RO_PASSWORD
      echo
    else
      log "roles" "CLAUDE_RO_PASSWORD ausente e sem terminal: roles pulados"
      SKIP_ROLES=1
    fi
  fi
fi

if [[ "$SKIP_ROLES" -eq 0 ]]; then
  export CLAUDE_RO_PASSWORD
  log "roles" "role claude_ro"
  run_roles_sql "$DB_DIR/roles/010_claude_ro.sql"
  log "grants" "GRANT SELECT em ecommerce_inbox"
  run_roles_sql "$DB_DIR/roles/020_grants_inbox.sql"
  log "grants" "GRANT SELECT em ecommerce_obs"
  run_roles_sql "$DB_DIR/roles/021_grants_obs.sql"
fi

log "done" "db/ aplicado"
