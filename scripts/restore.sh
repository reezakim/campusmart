#!/usr/bin/env bash
# Restore backup MariaDB CampuSmart (dan opsional tile Valhalla) di server produksi/baru.
# Contoh:
#   ./scripts/restore.sh backups/campusmart-db-20261214-020000.sql.gz
#   ./scripts/restore.sh backups/campusmart-db-20261214-020000.sql.gz --valhalla backups/campusmart-valhalla-20261214-020000.tar.gz --yes
set -euo pipefail

cd "$(dirname "$0")/.."

DB_DUMP=""
VALHALLA_ARCHIVE=""
AUTO_YES=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --valhalla)
      VALHALLA_ARCHIVE="${2:?path arsip valhalla wajib diisi}"
      shift 2
      ;;
    -y|--yes)
      AUTO_YES=true
      shift
      ;;
    -h|--help)
      echo "Penggunaan: $0 <path-db.sql.gz> [--valhalla <path-valhalla.tar.gz>] [--yes]"
      exit 0
      ;;
    *)
      if [[ -z "$DB_DUMP" ]]; then
        DB_DUMP="$1"
        shift
      else
        echo "Argumen tidak dikenal: $1" >&2
        exit 1
      fi
      ;;
  esac
done

if [[ -z "$DB_DUMP" || ! -f "$DB_DUMP" ]]; then
  echo "ERROR: File backup DB tidak ditemukan: ${DB_DUMP:-<kosong>}" >&2
  exit 1
fi

if [[ -n "$VALHALLA_ARCHIVE" && ! -f "$VALHALLA_ARCHIVE" ]]; then
  echo "ERROR: File arsip Valhalla tidak ditemukan: $VALHALLA_ARCHIVE" >&2
  exit 1
fi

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

DB_NAME="${DB_DATABASE:-campusmart}"
DB_USER="${DB_USERNAME:-campusmart}"
DB_PASSWORD="${DB_PASSWORD:?isi DB_PASSWORD di .env root atau backend/.env}"

echo "Memverifikasi integritas file backup..."
gzip -t "$DB_DUMP"
if [[ -f "$DB_DUMP.sha256" ]]; then
  sha256sum -c "$DB_DUMP.sha256"
fi

if [[ -n "$VALHALLA_ARCHIVE" ]]; then
  gzip -t "$VALHALLA_ARCHIVE"
  if [[ -f "$VALHALLA_ARCHIVE.sha256" ]]; then
    sha256sum -c "$VALHALLA_ARCHIVE.sha256"
  fi
fi

if [[ "$AUTO_YES" != "true" ]]; then
  echo "PERINGATAN: Restore akan menimpa data di database '$DB_NAME'."
  read -r -p "Lanjutkan restore? ketik 'YA' untuk lanjut: " CONFIRM
  if [[ "$CONFIRM" != "YA" ]]; then
    echo "Dibatalkan."
    exit 1
  fi
fi

echo "[1/3] Memastikan container MariaDB berjalan..."
docker compose up -d db
for i in $(seq 1 30); do
  if docker compose exec -T db healthcheck.sh --connect --innodb_initialized >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

echo "[2/3] Melakukan restore SQL ke database '$DB_NAME'..."
gzip -dc "$DB_DUMP" | docker compose exec -T -e MYSQL_PWD="$DB_PASSWORD" db mariadb -u "$DB_USER" "$DB_NAME"

if [[ -n "$VALHALLA_ARCHIVE" ]]; then
  echo "[3/3] Memulihkan arsip tile Valhalla ke volume valhalla-data..."
  docker compose -f compose.yaml -f compose.valhalla.yaml stop valhalla >/dev/null 2>&1 || true
  PROJECT_NAME="$(docker compose -f compose.yaml -f compose.valhalla.yaml config --format json | grep -oE '"name":\s*"[^"]+"' | head -n1 | cut -d'"' -f4)"
  VOLUME_NAME="${PROJECT_NAME}_valhalla-data"
  docker volume create "$VOLUME_NAME" >/dev/null
  docker run --rm -i -v "${VOLUME_NAME}:/custom_files" alpine:3.20 sh -c 'tar -xzf - -C /custom_files' < "$VALHALLA_ARCHIVE"
  echo "Tile Valhalla dipulihkan ke volume $VOLUME_NAME."
else
  echo "[3/3] Tidak ada arsip Valhalla yang diminta."
fi

echo "Verifikasi jumlah data utama di MariaDB:"
docker compose exec -T -e MYSQL_PWD="$DB_PASSWORD" db mariadb -u "$DB_USER" "$DB_NAME" -e \
  "SELECT (SELECT COUNT(*) FROM users) AS users, (SELECT COUNT(*) FROM universities) AS universities, (SELECT COUNT(*) FROM universities WHERE accreditation_status IS NOT NULL) AS with_accred, (SELECT COUNT(*) FROM university_campuses) AS campuses;"

echo "Restore selesai. Jalankan ./scripts/deploy-prod.sh untuk menjalankan/sinkronisasi stack."
