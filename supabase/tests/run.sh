#!/bin/bash
# Verifies the migrations, seed and booking rules on a throwaway local Postgres 18 + PostGIS
# (no Docker needed). Needs: brew install postgresql@18 postgis
# Usage: bash supabase/tests/run.sh
set -euo pipefail
export LC_ALL=en_US.UTF-8 LANG=en_US.UTF-8
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
B=/opt/homebrew/opt/postgresql@18/bin
PORT=${PGTEST_PORT:-55432}
DATA="$(mktemp -d)"
trap '"$B/pg_ctl" -D "$DATA/db" stop -m fast >/dev/null 2>&1 || true; rm -rf "$DATA"' EXIT

"$B/initdb" -D "$DATA/db" -U postgres --auth=trust -E UTF8 >/dev/null
"$B/pg_ctl" -D "$DATA/db" -o "-p $PORT -c listen_addresses=127.0.0.1 -c unix_socket_directories=''" -l "$DATA/pg.log" -w start >/dev/null

psql() { "$B/psql" -h 127.0.0.1 -p "$PORT" -U postgres -X -q "$@"; }
psql -d postgres -c "create database sparebirds"
psql -d sparebirds -v ON_ERROR_STOP=1 -f "$HERE/stubs.sql"
for f in "$ROOT"/supabase/migrations/*.sql; do
  echo "-- applying $(basename "$f")"
  # pg_cron is provided by hosted Supabase; the stub schema stands in for it here.
  sed -e '/create extension if not exists pg_cron/d' -e '/create extension if not exists pg_net/d' "$f" > "$DATA/m.sql"
  psql -d sparebirds -v ON_ERROR_STOP=1 -f "$DATA/m.sql" >/dev/null
done
echo "-- applying seed.sql"
psql -d sparebirds -v ON_ERROR_STOP=1 -f "$ROOT/supabase/seed.sql"
echo "MIGRATIONS_OK"
psql -d sparebirds -f "$HERE/tests.sql" 2>&1
