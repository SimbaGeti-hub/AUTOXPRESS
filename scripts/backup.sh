#!/usr/bin/env bash
# Saves a dated copy of the AutoXpress database in the backups folder.
set -e
cd "$(dirname "$0")/.."
mkdir -p backups
FILE="backups/autoxpress-$(date +%Y%m%d-%H%M).sql"
DUMP=pg_dump
[ -x /usr/lib/postgresql/18/bin/pg_dump ] && DUMP=/usr/lib/postgresql/18/bin/pg_dump
PGPASSWORD="${DB_PASSWORD:-autoxpress_dev}" "$DUMP" -h localhost -p "${DB_PORT:-5434}" -U autoxpress autoxpress > "$FILE"
echo "Backup saved to $FILE"
