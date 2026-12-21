#!/usr/bin/env bash
# Restaura um dump -Fc (gerado por db/dump.sh) em um banco do container.
# DESTRUTIVO: usa --clean --if-exists sobre o banco de destino. Exige --yes.
#
# Uso (Git Bash, raiz do repo):
#   bash db/restore.sh data/backups/ecommerce_obs-<ts>.dump ecommerce_obs --yes
#   Para restaurar globals (roles): docker exec -i lab-inbox-postgres sh -c 'psql -U "$POSTGRES_USER" -d postgres' < data/backups/globals-<ts>.sql
set -euo pipefail

CONTAINER="${PG_CONTAINER:-lab-inbox-postgres}"
DUMP="${1:-}"
TARGET="${2:-}"
CONFIRM="${3:-}"

if [[ -z "$DUMP" || -z "$TARGET" || "$CONFIRM" != "--yes" ]]; then
  echo "uso: bash db/restore.sh <arquivo.dump> <banco_destino> --yes" >&2
  exit 2
fi
if [[ ! -f "$DUMP" ]]; then
  echo "arquivo não encontrado: $DUMP" >&2
  exit 1
fi

docker exec -i "$CONTAINER" sh -c 'pg_restore -U "$POSTGRES_USER" -d "$1" --clean --if-exists --no-owner --no-acl' _ "$TARGET" < "$DUMP"
echo "restore concluído em $TARGET a partir de $DUMP"
