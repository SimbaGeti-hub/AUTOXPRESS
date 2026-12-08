#!/usr/bin/env bash
# Saves a dated copy of the AutoXpress database in the backups folder.
set -e
cd "$(dirname "$0")/.."
mkdir -p backups
FILE="backups/autoxpress-$(date +%Y%m%d-%H%M).sql"
PGPASSWORD="${DB_PASSWORD:-autoxpress_dev}" pg_dump -h localhost -p "${DB_PORT:-5434}" -U autoxpress autoxpress > "$FILE"
echo "Backup saved to $FILE"
