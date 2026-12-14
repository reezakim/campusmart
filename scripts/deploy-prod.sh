#!/usr/bin/env bash
# Script deploy produksi idempotent untuk CampuSmart (Ubuntu/Debian server dengan Docker Compose).
#
# Penggunaan:
#   ./scripts/deploy-prod.sh --init-env        # Buat template .env & backend/.env pada setup pertama
#   ./scripts/deploy-prod.sh                   # Deploy produksi (mengikuti ENABLE_VALHALLA di .env)
#   ./scripts/deploy-prod.sh --with-valhalla   # Deploy produksi beserta engine routing Valhalla
#   ./scripts/deploy-prod.sh --without-valhalla
#   ./scripts/deploy-prod.sh --skip-backup     # Lewati backup otomatis sebelum deploy
set -euo pipefail

cd "$(dirname "$0")/.."

INIT_ENV=false
WITH_VALHALLA=""
SKIP_BACKUP=false

for arg in "$@"; do
  case "$arg" in
    --init-env) INIT_ENV=true ;;
    --with-valhalla) WITH_VALHALLA="true" ;;
    --without-valhalla) WITH_VALHALLA="false" ;;
    --skip-backup) SKIP_BACKUP=true ;;
    -h|--help)
      sed -n '2,9p' "$0"
      exit 0
      ;;
    *)
      echo "Argumen tidak dikenal: $arg" >&2
      exit 1
      ;;
  esac
done

if [[ "$INIT_ENV" == "true" ]]; then
  if [[ ! -f .env ]]; then
    cp .env.example .env
    chmod 600 .env
    echo "Dibuat: .env (isi DB_PASSWORD dan DB_ROOT_PASSWORD)."
  else
    echo "Sudah ada: .env (tidak ditimpa)."
  fi
  if [[ ! -f backend/.env ]]; then
    cp backend/.env.example backend/.env
    sed -i \
      -e 's/^APP_ENV=.*/APP_ENV=production/' \
      -e 's/^APP_DEBUG=.*/APP_DEBUG=false/' \
      -e 's/^LOG_LEVEL=.*/LOG_LEVEL=warning/' \
      -e 's/^DB_HOST=.*/DB_HOST=db/' \
      -e 's|^VALHALLA_BASE_URL=.*|VALHALLA_BASE_URL=http://valhalla:8002|' \
      -e 's|^VALHALLA_REGION_LABEL=.*|VALHALLA_REGION_LABEL="Jawa Barat"|' \
      backend/.env
    chmod 600 backend/.env
    echo "Dibuat: backend/.env (isi APP_URL, DB_PASSWORD, dan GOOGLE_WEB_CLIENT_ID)."
  else
    echo "Sudah ada: backend/.env (tidak ditimpa)."
  fi
  echo "Selesai --init-env. Edit .env dan backend/.env lalu jalankan: ./scripts/deploy-prod.sh"
  exit 0
fi

# 1. Cek prasyarat
command -v docker >/dev/null 2>&1 || { echo "ERROR: docker belum terpasang." >&2; exit 1; }
docker compose version >/dev/null 2>&1 || { echo "ERROR: docker compose plugin belum terpasang." >&2; exit 1; }

if [[ ! -f .env || ! -f backend/.env ]]; then
  echo "ERROR: .env atau backend/.env belum ada. Jalankan './scripts/deploy-prod.sh --init-env' dulu." >&2
  exit 1
fi

get_env_val() {
  local file="$1" key="$2"
  local line
  line="$(grep -E "^${key}=" "$file" | tail -n1 || true)"
  local val="${line#*=}"
  val="${val%$'\r'}"
  val="${val%\"}"
  val="${val#\"}"
  val="${val%\'}"
  val="${val#\'}"
  printf '%s' "$val"
}

ROOT_DB_PASS="$(get_env_val .env DB_PASSWORD)"
ROOT_DB_ROOT_PASS="$(get_env_val .env DB_ROOT_PASSWORD)"
APP_PORT="$(get_env_val .env APP_PORT)"
APP_PORT="${APP_PORT:-8000}"
ENV_VALHALLA="$(get_env_val .env ENABLE_VALHALLA)"

APP_ENV_VAL="$(get_env_val backend/.env APP_ENV)"
APP_DEBUG_VAL="$(get_env_val backend/.env APP_DEBUG)"
APP_URL_VAL="$(get_env_val backend/.env APP_URL)"
APP_KEY_VAL="$(get_env_val backend/.env APP_KEY)"
BACK_DB_HOST="$(get_env_val backend/.env DB_HOST)"
BACK_DB_PASS="$(get_env_val backend/.env DB_PASSWORD)"
GOOGLE_CLIENT_ID="$(get_env_val backend/.env GOOGLE_WEB_CLIENT_ID)"

# 2. Validasi keamanan produksi
echo "[1/6] Memvalidasi konfigurasi produksi..."
[[ -n "$ROOT_DB_PASS" && "$ROOT_DB_PASS" != "ganti_dengan_password_kuat" ]] || { echo "ERROR: DB_PASSWORD di .env masih kosong/placeholder." >&2; exit 1; }
[[ -n "$ROOT_DB_ROOT_PASS" && "$ROOT_DB_ROOT_PASS" != "ganti_dengan_root_password_kuat" ]] || { echo "ERROR: DB_ROOT_PASSWORD di .env masih kosong/placeholder." >&2; exit 1; }
[[ "$ROOT_DB_PASS" == "$BACK_DB_PASS" ]] || { echo "ERROR: DB_PASSWORD di .env dan backend/.env tidak cocok." >&2; exit 1; }
[[ "$BACK_DB_HOST" == "db" ]] || { echo "ERROR: DB_HOST di backend/.env harus 'db' untuk Docker Compose." >&2; exit 1; }
[[ "$APP_ENV_VAL" == "production" ]] || { echo "ERROR: APP_ENV di backend/.env harus 'production' (saat ini: '$APP_ENV_VAL')." >&2; exit 1; }
[[ "$APP_DEBUG_VAL" == "false" ]] || { echo "ERROR: APP_DEBUG di backend/.env harus 'false' di produksi." >&2; exit 1; }
[[ "$APP_URL_VAL" == https://* ]] || { echo "PERINGATAN: APP_URL bukan https:// ($APP_URL_VAL). Android release mewajibkan HTTPS." >&2; }
[[ -n "$GOOGLE_CLIENT_ID" ]] || { echo "ERROR: GOOGLE_WEB_CLIENT_ID di backend/.env wajib diisi." >&2; exit 1; }

if [[ -z "$APP_KEY_VAL" ]]; then
  echo "APP_KEY kosong — membuat APP_KEY baru..."
  NEW_KEY="base64:$(openssl rand -base64 32)"
  sed -i "s|^APP_KEY=.*|APP_KEY=${NEW_KEY}|" backend/.env
  echo "APP_KEY baru ditulis ke backend/.env."
fi

if [[ -z "$WITH_VALHALLA" ]]; then
  WITH_VALHALLA="${ENV_VALHALLA:-false}"
fi

COMPOSE_FILES=(-f compose.yaml -f compose.prod.yaml)
if [[ "$WITH_VALHALLA" == "true" ]]; then
  COMPOSE_FILES+=(-f compose.valhalla.yaml)
fi

# 3. Backup otomatis sebelum deploy jika MariaDB sudah berjalan
if [[ "$SKIP_BACKUP" != "true" ]] && docker compose "${COMPOSE_FILES[@]}" ps --status running --services 2>/dev/null | grep -qx "db"; then
  echo "[2/6] Mengambil backup pre-deploy otomatis..."
  ./scripts/backup.sh
else
  echo "[2/6] Backup pre-deploy dilewati (DB belum berjalan atau --skip-backup)."
fi

# 4. Build image & jalankan stack
echo "[3/6] Membangun image dan menyalakan layanan (${COMPOSE_FILES[*]})..."
docker compose "${COMPOSE_FILES[@]}" up -d --build --remove-orphans

echo "[4/6] Menunggu MariaDB healthy..."
for i in $(seq 1 40); do
  if docker compose "${COMPOSE_FILES[@]}" exec -T db healthcheck.sh --connect --innodb_initialized >/dev/null 2>&1; then
    break
  fi
  if [[ "$i" -eq 40 ]]; then
    echo "ERROR: MariaDB tidak kunjung healthy." >&2
    exit 1
  fi
  sleep 2
done

# 5. Migrasi & optimasi cache Laravel + restart nginx (hindari stale IP app:9000)
echo "[5/6] Menjalankan migrasi database dan cache produksi Laravel..."
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan migrate --force
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan config:cache
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan route:cache
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan view:cache
docker compose "${COMPOSE_FILES[@]}" restart web

# 6. Smoke check pasca-deploy
echo "[6/6] Menjalankan verifikasi pasca-deploy..."
sleep 2
HTTP_UP="$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:${APP_PORT}/up" || echo "000")"
HTTP_AUTH="$(curl -s -o /dev/null -w '%{http_code}' -X POST "http://127.0.0.1:${APP_PORT}/api/routes/plan" -H 'Accept: application/json' -H 'Content-Type: application/json' -d '{}' || echo "000")"

echo "  - GET  http://127.0.0.1:${APP_PORT}/up              -> HTTP $HTTP_UP"
echo "  - POST http://127.0.0.1:${APP_PORT}/api/routes/plan -> HTTP $HTTP_AUTH (diharapkan 401 untuk guest)"

if [[ "$HTTP_UP" != "200" || "$HTTP_AUTH" != "401" ]]; then
  echo "ERROR: Smoke check gagal! Cek log: docker compose ${COMPOSE_FILES[*]} logs --tail 50" >&2
  exit 1
fi

docker compose "${COMPOSE_FILES[@]}" exec -T -e XDG_CONFIG_HOME=/tmp app php artisan tinker --execute='
echo "  - DB Catalog: universities=" . \DB::table("universities")->count()
  . ", with_accred=" . \DB::table("universities")->whereNotNull("accreditation_status")->count()
  . ", users=" . \DB::table("users")->count() . PHP_EOL;
'

if [[ "$WITH_VALHALLA" == "true" ]]; then
  VAL_STATUS="$(docker compose "${COMPOSE_FILES[@]}" exec -T valhalla curl -fsS http://127.0.0.1:8002/status 2>/dev/null || true)"
  if [[ -n "$VAL_STATUS" ]]; then
    echo "  - Valhalla status: READY"
  else
    echo "  - Valhalla status: masih mengunduh/membangun tile (pantau dengan: docker compose ${COMPOSE_FILES[*]} logs -f valhalla)"
  fi
fi

echo ""
echo "Deploy produksi CampuSmart SELESAI."
echo "Arahkan reverse proxy HTTPS (Nginx/Caddy/Cloudflare Tunnel) ke http://127.0.0.1:${APP_PORT}."
