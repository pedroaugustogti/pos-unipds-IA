#!/usr/bin/env bash
# Gera dump dos bancos do lab (formato custom -Fc) e dos roles (globals) em data/backups/.
# data/ é gitignored: os dumps têm dados de e-mail/cliente e NÃO devem ir para o repo.
#
# Uso (Git Bash, raiz do repo):
#   bash db/dump.sh                          # ecommerce_inbox + ecommerce_obs
#   bash db/dump.sh ecommerce_inbox          # um banco só
set -euo pipefail

DB_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$DB_DIR/.." && pwd)"
CONTAINER="${PG_CONTAINER:-lab-inbox-postgres}"
OUT_DIR="${DUMP_DIR:-$ROOT/data/backups}"
TS="$(date -u +%Y%m%dT%H%M%SZ)"

DBS=("$@")
if [[ ${#DBS[@]} -eq 0 ]]; then
  DBS=(ecommerce_inbox ecommerce_obs)
fi

mkdir -p "$OUT_DIR"

# Roles e senhas (hashes) ficam só no globals, que também vai para data/
docker exec "$CONTAINER" sh -c 'pg_dumpall -U "$POSTGRES_USER" --globals-only' > "$OUT_DIR/globals-$TS.sql"
echo "globals -> $OUT_DIR/globals-$TS.sql"

for db in "${DBS[@]}"; do
  out="$OUT_DIR/$db-$TS.dump"
  docker exec "$CONTAINER" sh -c 'pg_dump -U "$POSTGRES_USER" -d "$1" -Fc --no-owner --no-acl' _ "$db" > "$out"
  echo "$db -> $out"
done
