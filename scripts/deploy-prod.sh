#!/usr/bin/env bash
# Script 1-klik deploy produksi CampuSmart (Laravel PHP 13 API + Laravel Rust Web + MariaDB + Valhalla + opsional Cloudflare Tunnel).
#
# Penggunaan:
#   ./scripts/deploy-prod.sh --init-env          # Buat template .env, backend/.env, dan web-rust/.env
#   ./scripts/deploy-prod.sh                     # Deploy penuh sesuai .env (1x klik!)
#   ./scripts/deploy-prod.sh --with-valhalla     # Paksa aktifkan Valhalla
#   ./scripts/deploy-prod.sh --without-valhalla  # Deploy tanpa Valhalla
#   ./scripts/deploy-prod.sh --without-web       # Deploy API PHP saja tanpa web-rust
#   ./scripts/deploy-prod.sh --skip-backup       # Lewati backup otomatis pre-deploy
set -euo pipefail

cd "$(dirname "$0")/.."

INIT_ENV=false
WITH_VALHALLA=""
WITH_WEB=""
SKIP_BACKUP=false

for arg in "$@"; do
  case "$arg" in
    --init-env) INIT_ENV=true ;;
    --with-valhalla) WITH_VALHALLA="true" ;;
    --without-valhalla) WITH_VALHALLA="false" ;;
    --with-web) WITH_WEB="true" ;;
    --without-web) WITH_WEB="false" ;;
    --skip-backup) SKIP_BACKUP=true ;;
    -h|--help)
      sed -n '2,10p' "$0"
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
    echo "Dibuat: .env (isi DB_PASSWORD, DB_ROOT_PASSWORD, dan opsional CLOUDFLARE_TUNNEL_TOKEN)."
  else
    echo "Sudah ada: .env (tidak ditimpa)."
  fi
  if [[ ! -f backend/.env ]]; then
    cp backend/.env.example backend/.env
    sed -i \
      -e 's/^APP_ENV=.*/APP_ENV=production/' \
      -e 's/^APP_DEBUG=.*/APP_DEBUG=false/' \
      -e 's|^APP_URL=.*|APP_URL=https://campusmart.reezakim.my.id|' \
      -e 's/^LOG_LEVEL=.*/LOG_LEVEL=warning/' \
      -e 's/^DB_HOST=.*/DB_HOST=db/' \
      -e 's|^VALHALLA_BASE_URL=.*|VALHALLA_BASE_URL=http://valhalla:8002|' \
      -e 's|^VALHALLA_REGION_LABEL=.*|VALHALLA_REGION_LABEL="Jawa Barat"|' \
      backend/.env
    chmod 600 backend/.env
    echo "Dibuat: backend/.env (isi DB_PASSWORD dan opsional GOOGLE_WEB_CLIENT_ID)."
  else
    echo "Sudah ada: backend/.env (tidak ditimpa)."
  fi
  if [[ ! -f web-rust/.env ]]; then
    cp web-rust/.env.example web-rust/.env
    chmod 600 web-rust/.env
    echo "Dibuat: web-rust/.env (APP_KEY akan otomatis dibuat saat deploy)."
  else
    echo "Sudah ada: web-rust/.env (tidak ditimpa)."
  fi
  echo "Selesai --init-env. Edit .env dan backend/.env lalu jalankan: ./scripts/deploy-prod.sh"
  exit 0
fi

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
ENV_WEB="$(get_env_val .env ENABLE_WEB_RUST)"
CF_TOKEN="$(get_env_val .env CLOUDFLARE_TUNNEL_TOKEN)"

APP_ENV_VAL="$(get_env_val backend/.env APP_ENV)"
APP_DEBUG_VAL="$(get_env_val backend/.env APP_DEBUG)"
APP_URL_VAL="$(get_env_val backend/.env APP_URL)"
APP_KEY_VAL="$(get_env_val backend/.env APP_KEY)"
BACK_DB_HOST="$(get_env_val backend/.env DB_HOST)"
BACK_DB_PASS="$(get_env_val backend/.env DB_PASSWORD)"
GOOGLE_CLIENT_ID="$(get_env_val backend/.env GOOGLE_WEB_CLIENT_ID)"

echo "[1/6] Memvalidasi konfigurasi produksi..."
[[ -n "$ROOT_DB_PASS" && "$ROOT_DB_PASS" != "ganti_dengan_password_kuat" ]] || { echo "ERROR: DB_PASSWORD di .env masih kosong/placeholder." >&2; exit 1; }
[[ -n "$ROOT_DB_ROOT_PASS" && "$ROOT_DB_ROOT_PASS" != "ganti_dengan_root_password_kuat" ]] || { echo "ERROR: DB_ROOT_PASSWORD di .env masih kosong/placeholder." >&2; exit 1; }
[[ "$ROOT_DB_PASS" == "$BACK_DB_PASS" ]] || { echo "ERROR: DB_PASSWORD di .env dan backend/.env tidak cocok." >&2; exit 1; }
[[ "$BACK_DB_HOST" == "db" ]] || { echo "ERROR: DB_HOST di backend/.env harus 'db' untuk Docker Compose." >&2; exit 1; }
[[ "$APP_ENV_VAL" == "production" ]] || { echo "ERROR: APP_ENV di backend/.env harus 'production' (saat ini: '$APP_ENV_VAL')." >&2; exit 1; }
[[ "$APP_DEBUG_VAL" == "false" ]] || { echo "ERROR: APP_DEBUG di backend/.env harus 'false' di produksi." >&2; exit 1; }
[[ "$APP_URL_VAL" == https://* ]] || { echo "PERINGATAN: APP_URL bukan https:// ($APP_URL_VAL). Android release mewajibkan HTTPS." >&2; }

if [[ -z "$APP_KEY_VAL" ]]; then
  NEW_KEY="base64:$(openssl rand -base64 32)"
  sed -i "s|^APP_KEY=.*|APP_KEY=${NEW_KEY}|" backend/.env
  echo "  - APP_KEY baru dibuat untuk backend/.env."
fi

if [[ -z "$WITH_VALHALLA" ]]; then
  WITH_VALHALLA="${ENV_VALHALLA:-false}"
fi
if [[ -z "$WITH_WEB" ]]; then
  WITH_WEB="${ENV_WEB:-true}"
fi

# Siapkan web-rust/.env otomatis bila ENABLE_WEB_RUST=true
if [[ "$WITH_WEB" == "true" ]]; then
  if [[ ! -f web-rust/.env ]]; then
    cp web-rust/.env.example web-rust/.env
    chmod 600 web-rust/.env
  fi
  WEB_KEY_VAL="$(get_env_val web-rust/.env APP_KEY)"
  if [[ -z "$WEB_KEY_VAL" ]]; then
    NEW_WEB_KEY="base64:$(openssl rand -base64 32)"
    sed -i "s|^APP_KEY=.*|APP_KEY=${NEW_WEB_KEY}|" web-rust/.env
    echo "  - APP_KEY baru dibuat untuk web-rust/.env."
  fi
  if [[ -n "$APP_URL_VAL" ]]; then
    sed -i "s|^APP_URL=.*|APP_URL=${APP_URL_VAL}|" web-rust/.env
  fi
  if [[ -n "$GOOGLE_CLIENT_ID" ]]; then
    sed -i "s|^GOOGLE_WEB_CLIENT_ID=.*|GOOGLE_WEB_CLIENT_ID=${GOOGLE_CLIENT_ID}|" web-rust/.env
  fi
fi

COMPOSE_FILES=(-f compose.yaml -f compose.prod.yaml)
if [[ "$WITH_WEB" == "true" ]]; then
  COMPOSE_FILES+=(-f compose.web.yaml)
fi
if [[ "$WITH_VALHALLA" == "true" ]]; then
  COMPOSE_FILES+=(-f compose.valhalla.yaml)
fi
if [[ -n "$CF_TOKEN" ]]; then
  COMPOSE_FILES+=(-f compose.tunnel.yaml)
fi

if [[ "$SKIP_BACKUP" != "true" ]] && docker compose "${COMPOSE_FILES[@]}" ps --status running --services 2>/dev/null | grep -qx "db"; then
  echo "[2/6] Mengambil backup pre-deploy otomatis..."
  ./scripts/backup.sh
else
  echo "[2/6] Backup pre-deploy dilewati (DB belum berjalan atau --skip-backup)."
fi

echo "[3/6] Membangun image dan menyalakan stack (${COMPOSE_FILES[*]})..."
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

echo "[5/6] Menjalankan migrasi database & cache produksi Laravel..."
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan migrate --force
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan config:cache
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan route:cache
docker compose "${COMPOSE_FILES[@]}" exec -T app php artisan view:cache
docker compose "${COMPOSE_FILES[@]}" restart web

echo "[6/6] Menjalankan smoke check pasca-deploy..."
sleep 2
HTTP_UP="$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:${APP_PORT}/up" || echo "000")"
HTTP_AUTH="$(curl -s -o /dev/null -w '%{http_code}' -X POST "http://127.0.0.1:${APP_PORT}/api/routes/plan" -H 'Accept: application/json' -H 'Content-Type: application/json' -d '{}' || echo "000")"

echo "  - PHP API /up               -> HTTP $HTTP_UP"
echo "  - PHP API /api/routes/plan  -> HTTP $HTTP_AUTH (guest harus 401)"

if [[ "$HTTP_UP" != "200" || "$HTTP_AUTH" != "401" ]]; then
  echo "ERROR: Smoke check PHP API gagal!" >&2
  exit 1
fi

if [[ "$WITH_WEB" == "true" ]]; then
  APP_HOST="$(printf '%s' "${APP_URL_VAL:-https://campusmart.reezakim.my.id}" | sed -E 's|^https?://([^/:]+).*|\1|')"
  APP_PROTO="$(printf '%s' "${APP_URL_VAL:-https://campusmart.reezakim.my.id}" | sed -E 's|^(https?)://.*|\1|')"
  [[ "$APP_PROTO" == "http" || "$APP_PROTO" == "https" ]] || APP_PROTO="https"

  HTTP_WEB_HEALTH="$(curl -s -o /dev/null -w '%{http_code}' -H "Host: ${APP_HOST}" "http://127.0.0.1:${APP_PORT}/web-health" || echo "000")"
  HTTP_LOGIN="$(curl -s -o /dev/null -w '%{http_code}' -H "Host: ${APP_HOST}" -H "X-Forwarded-Proto: ${APP_PROTO}" "http://127.0.0.1:${APP_PORT}/login" || echo "000")"
  echo "  - Rust Web /web-health      -> HTTP $HTTP_WEB_HEALTH"
  echo "  - Rust Web /login (${APP_HOST}) -> HTTP $HTTP_LOGIN"
  if [[ "$HTTP_WEB_HEALTH" != "200" || "$HTTP_LOGIN" != "200" ]]; then
    echo "ERROR: Smoke check Web Laravel Rust gagal!" >&2
    exit 1
  fi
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
    echo "  - Valhalla status: masih mengunduh/membangun tile (pantau: docker compose ${COMPOSE_FILES[*]} logs -f valhalla)"
  fi
fi

echo ""
echo "Deploy produksi CampuSmart SELESAI!"
echo "URL internal gateway: http://127.0.0.1:${APP_PORT}"
if [[ -n "$CF_TOKEN" ]]; then
  echo "Cloudflare Tunnel: AKTIF (domain publik: ${APP_URL_VAL})"
else
  echo "Arahkan reverse proxy HTTPS / Cloudflare Tunnel (${APP_URL_VAL}) ke http://127.0.0.1:${APP_PORT}."
fi
