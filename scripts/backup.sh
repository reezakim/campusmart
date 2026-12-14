#!/usr/bin/env bash
# Backup MariaDB CampuSmart (dan opsional tile Valhalla) lewat Docker Compose.
# Contoh:
#   ./scripts/backup.sh
#   ./scripts/backup.sh --with-valhalla
set -euo pipefail

cd "$(dirname "$0")/.."

WITH_VALHALLA=false
for arg in "$@"; do
  case "$arg" in
    --with-valhalla) WITH_VALHALLA=true ;;
    -h|--help)
      echo "Penggunaan: $0 [--with-valhalla]"
      echo "Env opsional: BACKUP_DIR=./backups KEEP_DAYS=7"
      exit 0
      ;;
    *)
      echo "Argumen tidak dikenal: $arg" >&2
      exit 1
      ;;
  esac
done

# Muat .env root (jika belum di-export di shell) tanpa menimpa variabel yang sudah ada.
load_env_file() {
  local file="$1"
  [[ -f "$file" ]] || return 0
  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    [[ -z "$line" || "$line" =~ ^[[:space:]]*# ]] && continue
    if [[ "$line" =~ ^([A-Za-z_][A-Za-z0-9_]*)=(.*)$ ]]; then
      local key="${BASH_REMATCH[1]}"
      local val="${BASH_REMATCH[2]}"
      val="${val%\"}"
      val="${val#\"}"
      val="${val%\'}"
      val="${val#\'}"
      if [[ -z "${!key:-}" ]]; then
        export "$key=$val"
      fi
    fi
  done < "$file"
}

load_env_file ".env"
load_env_file "backend/.env"

BACKUP_DIR="${BACKUP_DIR:-./backups}"
KEEP_DAYS="${KEEP_DAYS:-7}"
DB_NAME="${DB_DATABASE:-campusmart}"
DB_USER="${DB_USERNAME:-campusmart}"
DB_PASSWORD="${DB_PASSWORD:?isi DB_PASSWORD di .env root atau backend/.env}"

mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y%m%d-%H%M%S)"
DB_FILE="$BACKUP_DIR/campusmart-db-$STAMP.sql.gz"
TMP_FILE="$DB_FILE.tmp"

trap 'rm -f "$TMP_FILE"' EXIT

echo "[1/2] Membuat dump MariaDB ($DB_NAME)..."
docker compose exec -T -e MYSQL_PWD="$DB_PASSWORD" db \
  mariadb-dump --single-transaction --quick --routines --triggers --no-tablespaces \
  -u "$DB_USER" "$DB_NAME" | gzip -9 > "$TMP_FILE"

# Verifikasi integritas gzip & pastikan dump tidak kosong
gzip -t "$TMP_FILE"
if [[ $(gzip -dc "$TMP_FILE" | head -c 1024 | wc -c) -lt 100 ]]; then
  echo "ERROR: Hasil dump SQL terlalu kecil / kosong!" >&2
  exit 1
fi

mv "$TMP_FILE" "$DB_FILE"
sha256sum "$DB_FILE" > "$DB_FILE.sha256"
DB_SIZE="$(du -h "$DB_FILE" | awk '{print $1}')"
echo "Backup DB tersimpan & terverifikasi: $DB_FILE ($DB_SIZE)"

if [[ "$WITH_VALHALLA" == "true" ]]; then
  echo "[2/2] Membuat arsip tile Valhalla (valhalla_tiles.tar + valhalla.json)..."
  VALHALLA_FILE="$BACKUP_DIR/campusmart-valhalla-$STAMP.tar.gz"
  VALHALLA_TMP="$VALHALLA_FILE.tmp"
  trap 'rm -f "$TMP_FILE" "$VALHALLA_TMP"' EXIT

  if ! docker compose -f compose.yaml -f compose.valhalla.yaml ps --status running --services | grep -qx "valhalla"; then
    echo "ERROR: Container valhalla tidak sedang berjalan." >&2
    exit 1
  fi

  docker compose -f compose.yaml -f compose.valhalla.yaml exec -T valhalla \
    tar -czf - -C /custom_files valhalla_tiles.tar valhalla.json file_hashes.txt > "$VALHALLA_TMP"

  gzip -t "$VALHALLA_TMP"
  mv "$VALHALLA_TMP" "$VALHALLA_FILE"
  sha256sum "$VALHALLA_FILE" > "$VALHALLA_FILE.sha256"
  VAL_SIZE="$(du -h "$VALHALLA_FILE" | awk '{print $1}')"
  echo "Backup Valhalla tersimpan & terverifikasi: $VALHALLA_FILE ($VAL_SIZE)"
else
  echo "[2/2] Backup Valhalla dilewati (pakai --with-valhalla jika ingin ikut mengarsipkan tile)."
fi

find "$BACKUP_DIR" -maxdepth 1 \( -name 'campusmart-*.sql.gz*' -o -name 'campusmart-valhalla-*.tar.gz*' \) \
  -type f -mtime +"$KEEP_DAYS" -delete
echo "Selesai. Retensi backup: $KEEP_DAYS hari."
