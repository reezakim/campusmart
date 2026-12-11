#!/usr/bin/env bash
# Backup MariaDB CampuSmart lewat docker compose, simpan 7 hari terakhir.
set -euo pipefail

cd "$(dirname "$0")/.."

BACKUP_DIR="${BACKUP_DIR:-./backups}"
KEEP_DAYS="${KEEP_DAYS:-7}"
DB_NAME="${DB_DATABASE:-campusmart}"
DB_USER="${DB_USERNAME:-campusmart}"
DB_PASSWORD="${DB_PASSWORD:?isi DB_PASSWORD di .env root}"

mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y%m%d-%H%M%S)"
FILE="$BACKUP_DIR/campusmart-$STAMP.sql.gz"

docker compose exec -T -e MYSQL_PWD="$DB_PASSWORD" db \
  mariadb-dump --single-transaction --quick --no-tablespaces \
  -u "$DB_USER" "$DB_NAME" | gzip -9 > "$FILE"

echo "Backup tersimpan: $FILE"
find "$BACKUP_DIR" -name 'campusmart-*.sql.gz' -type f -mtime +"$KEEP_DAYS" -delete
