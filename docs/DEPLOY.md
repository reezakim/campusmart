# DEPLOY — CampuSmart

## 1. Gambaran

| Bagian | Dev (laptop) | Produksi |
|---|---|---|
| Backend | **Laragon** atau `docker compose` | `docker compose` di server |
| DB | MariaDB Laragon / container | container `mariadb:11.4` + volume |
| App | `./gradlew installDebug` ke emulator/HP | APK release bertanda tangan |

HP butuh backend yang bisa diakses: emulator → `http://10.0.2.2:8000/`; HP fisik di WiFi yang sama → `http://<IP-laptop>:8000/`; produksi → `https://<domain>/` (wajib HTTPS).

## 2. Docker Compose (server atau laptop)

`docker/php/Dockerfile`:
```dockerfile
FROM php:8.4-fpm-bookworm
RUN apt-get update && apt-get install -y --no-install-recommends git unzip libzip-dev libicu-dev \
 && docker-php-ext-install pdo_mysql intl zip bcmath opcache \
 && rm -rf /var/lib/apt/lists/*
COPY --from=composer:2 /usr/bin/composer /usr/bin/composer
WORKDIR /var/www/html
COPY backend/ ./
RUN composer install --no-dev --optimize-autoloader --no-interaction \
 && chown -R www-data:www-data storage bootstrap/cache
USER www-data
```

`docker/nginx/default.conf`:
```nginx
server {
  listen 80;
  root /var/www/html/public;
  index index.php;
  client_max_body_size 1m;
  location / { try_files $uri $uri/ /index.php?$query_string; }
  location ~ \.php$ {
    fastcgi_pass app:9000;
    fastcgi_param SCRIPT_FILENAME $realpath_root$fastcgi_script_name;
    include fastcgi_params;
  }
  location ~ /\.(?!well-known) { deny all; }
}
```

`compose.yaml`:
```yaml
services:
  app:
    build: { context: ., dockerfile: docker/php/Dockerfile }
    env_file: backend/.env
    depends_on: { db: { condition: service_healthy } }
    restart: unless-stopped
  web:
    image: nginx:1.27-alpine
    ports: [ "8000:80" ]
    volumes:
      - ./docker/nginx/default.conf:/etc/nginx/conf.d/default.conf:ro
      - ./backend/public:/var/www/html/public:ro   # file statis langsung dari repo
    depends_on: [ app ]
    restart: unless-stopped
  db:
    image: mariadb:11.4
    environment:
      MARIADB_DATABASE: ${DB_DATABASE:-campusmart}
      MARIADB_USER: ${DB_USERNAME:-campusmart}
      MARIADB_PASSWORD: ${DB_PASSWORD:?isi DB_PASSWORD di .env root}
      MARIADB_ROOT_PASSWORD: ${DB_ROOT_PASSWORD:?isi DB_ROOT_PASSWORD}
    volumes: [ "db-data:/var/lib/mysql" ]
    healthcheck:
      test: ["CMD", "healthcheck.sh", "--connect", "--innodb_initialized"]
      interval: 10s
      retries: 10
    restart: unless-stopped
volumes: { db-data: {} }
```
Catatan: di `backend/.env` untuk Docker, `DB_HOST=db`. Port DB **tidak** dibuka ke luar.

Langkah:
```bash
cp backend/.env.example backend/.env      # isi APP_KEY, DB_*, GOOGLE_WEB_CLIENT_ID
printf "DB_PASSWORD=...\nDB_ROOT_PASSWORD=...\n" > .env   # untuk compose (sama dengan backend/.env)
docker compose up -d --build
docker compose exec app php artisan key:generate --force   # sekali, kalau APP_KEY kosong
docker compose exec app php artisan migrate --force
docker compose exec app php artisan config:cache
curl -i http://localhost:8000/up
```

**HTTPS produksi:** taruh reverse proxy di depan port 8000 (Caddy, Nginx Proxy Manager, atau Cloudflare Tunnel). Android release **menolak** HTTP biasa.

### 2.1 Deploy Produksi 1x Klik (`https://campusmart.reezakim.my.id`) & Migrasi Backup

Repository menyediakan stack produksi terpadu:
- `compose.prod.yaml` — PHP immutable (`www-data`), unified Nginx gateway (`docker/nginx/prod.conf`: `/api/*`, `/privacy`, `/delete-account`, `/up` → Laravel PHP; `/` → Laravel Rust) bind ke `127.0.0.1:8000`, rotasi log Docker (`10m x 3`).
- `compose.web.yaml` — aplikasi Web **Laravel Rust + Vue 3 + Inertia** (`web-rust/Dockerfile` multi-stage, session terenkripsi persisten pada volume `web-rust-sessions`).
- `compose.valhalla.yaml` — routing engine privat **Valhalla 3.5.1** (ekstrak Jawa Barat).
- `compose.tunnel.yaml` — opsional **Cloudflare Tunnel** otomatis bila `CLOUDFLARE_TUNNEL_TOKEN` diisi di `.env`.
- `scripts/backup.sh [--with-valhalla]` — dump MariaDB (`campusmart-db-*.sql.gz` + `.sha256`) dan opsional arsip tile Valhalla (`campusmart-valhalla-*.tar.gz` + `.sha256`).
- `scripts/restore.sh <db.sql.gz> [--valhalla <valhalla.tar.gz>] [--yes]` — verifikasi SHA-256, restore MariaDB, dan opsional pulihkan tile Valhalla.
- `scripts/deploy-prod.sh` — **1x klik deploy produksi**: validasi keamanan, auto-generate `APP_KEY` untuk PHP & Rust, sinkron `APP_URL`/`GOOGLE_WEB_CLIENT_ID`, backup pre-deploy otomatis, build & start seluruh stack, `migrate --force`, cache Laravel, restart Nginx, dan smoke check otomatis (`/up` → 200, `/api/routes/plan` guest → 401, `/web-health` → 200, `/login` → 200).

Alur setup server produksi baru (1x klik setelah `.env` diisi):
```bash
# 1. Clone repo & buat template env
git clone https://github.com/reezakim/campusmart.git && cd campusmart
./scripts/deploy-prod.sh --init-env
nano .env            # isi DB_PASSWORD, DB_ROOT_PASSWORD, opsional CLOUDFLARE_TUNNEL_TOKEN
nano backend/.env    # pastikan APP_URL=https://campusmart.reezakim.my.id, DB_PASSWORD (sama), opsional GOOGLE_WEB_CLIENT_ID

# 2. (Opsional) Restore backup DB (4.303 universitas) + tile Valhalla dari server laptop
./scripts/restore.sh backups/campusmart-db-<STAMP>.sql.gz \
  --valhalla backups/campusmart-valhalla-<STAMP>.tar.gz

# 3. Deploy penuh 1x klik (PHP API + Laravel Rust Web + MariaDB + Valhalla + Cloudflare Tunnel)
./scripts/deploy-prod.sh
```

Di Cloudflare Zero Trust Dashboard → **Public Hostname**: arahkan `campusmart.reezakim.my.id` ke `HTTP` → `127.0.0.1:8000`.

Cron backup harian di server produksi (opsional, 02:00 WIB):
```cron
0 2 * * * cd /path/to/campusmart && ./scripts/backup.sh >> /var/log/campusmart-backup.log 2>&1
```

## 3. Laragon (Windows)

1. Laragon Full. Menu → PHP → pilih versi 8.4 (unduh via Laragon jika belum ada). Pastikan ekstensi `intl`, `zip`, `pdo_mysql` aktif.
2. DB: Laragon bawaan MySQL. Pilih salah satu:
   - Pasang MariaDB lewat Menu → Tools → Quick add → MariaDB, lalu pilih sebagai DB aktif; `DB_CONNECTION=mariadb`.
   - Atau pakai MySQL bawaan; ubah `DB_CONNECTION=mysql`. Skema kita tidak memakai fitur khusus MariaDB, jadi aman.
3. Salin folder `backend` ke `C:\laragon\www\campusmart` → Laragon membuat `http://campusmart.test`.
4. Terminal Laragon:
   ```bash
   cd C:\laragon\www\campusmart
   composer install
   copy .env.example .env && php artisan key:generate
   php artisan migrate
   php artisan serve --host=0.0.0.0 --port=8000   # supaya HP/emulator bisa akses
   ```
5. HP fisik: `local.properties` → `api.baseUrl=http://<IP-laptop>:8000/`. Izinkan port 8000 di Windows Firewall.

## 4. Google Cloud (Google login) — sekali saja

1. console.cloud.google.com → buat project "CampuSmart".
2. **OAuth consent screen**: External, nama app, email dukungan, link `https://<domain>/privacy`. Tambah test users selama status "Testing".
3. **Credentials → Create OAuth client ID → Web application**. Salin Client ID → `GOOGLE_WEB_CLIENT_ID` (backend) **dan** `google.webClientId` (Android `local.properties`). Ya, Android memakai **Web** client ID sebagai `serverClientId`.
4. **Credentials → OAuth client ID → Android**: package `id.campusmart.app` + SHA-1.
   - SHA-1 debug: `cd android && ./gradlew signingReport`.
   - SHA-1 release: `keytool -list -v -keystore campusmart-release.jks -alias campusmart`.
   - Buat **dua** Android client (debug & release), masing-masing SHA-1 sendiri.
5. Error klasik: `NoCredentialException` / "developer console is not set up correctly" = SHA-1 atau package name tidak cocok.

## 5. Build APK release

```bash
keytool -genkeypair -v -keystore campusmart-release.jks -alias campusmart -keyalg RSA -keysize 2048 -validity 10000
```
Simpan `.jks` **di luar repo** + backup di tempat aman (hilang = tidak bisa update app).

`android/keystore.properties` (di-gitignore):
```
storeFile=/path/aman/campusmart-release.jks
storePassword=...
keyAlias=campusmart
keyPassword=...
```
`app/build.gradle.kts` membaca file itu untuk `signingConfigs.release`. Lalu:
```bash
cd android && ./gradlew assembleRelease
# hasil: app/build/outputs/apk/release/app-release.apk
```
Naikkan `versionCode` setiap rilis.

## 6. Distribusi

| Cara | Biaya | Catatan |
|---|---|---|
| **Sideload APK** (link unduh / grup WA / Drive) | gratis | User aktifkan "Install unknown apps". Untuk HP bersertifikat Google di Indonesia, mulai 30 Sep 2026 berlaku **verifikasi developer Android**: daftar akun di Android Developer Console. Untuk project kampus ada akun **limited distribution** (gratis, tanpa KTP, maks 50 perangkat). |
| Google Play | US$25 sekali | Akun pribadi baru wajib **closed testing 12 tester selama 14 hari** sebelum produksi. Butuh link privacy policy & cara hapus akun (sudah ada di backend). |
| Firebase App Distribution | gratis | Enak untuk tester; tetap tunduk aturan verifikasi developer. |

Rekomendasi: fase uji coba di kelas → sideload + akun limited distribution. Kalau mau publik → Play Store.

## 7. Provisioning Routing Engine Privat (Valhalla — V2 Route)

Layanan rute CampuSmart (`POST /api/routes/plan`) memakai **Valhalla** self-hosted yang hanya dapat diakses secara privat oleh container Laravel (tidak boleh diekspos ke publik dan tidak memakai endpoint demo publik).

### Spesifikasi minimal node routing
- **Disk kosong:** minimal **10–20 GB** (ekstrak regional Jawa Barat `west_java-latest.osm.pbf` ~331 MB + tile Valhalla ~1,5 GB; gunakan ≥20 GB untuk seluruh Pulau Jawa/Indonesia).
- **RAM:** minimal **4 GB** (atau `3,8 GiB` + `2 GiB` swap untuk ekstrak Jawa Barat dengan `build_admins: "False"`).
- **CPU:** ≥2 vCPU.

### Cara menyalakan Valhalla
1. Pastikan `backend/.env` menyetel `VALHALLA_BASE_URL=http://valhalla:8002` (jika satu stack Docker) atau URL jaringan privat internal node routing (`VALHALLA_REGION_LABEL="Jawa Barat"`).
2. Jalankan stack gabungan (dan restart `web` agar Nginx mengambil IP internal baru container `app`):
   ```bash
   docker compose -f compose.yaml -f compose.valhalla.yaml up -d valhalla app
   docker compose restart web
   docker compose exec app php artisan config:clear
   ```
   Compose memakai image terpin `ghcr.io/gis-ops/docker-valhalla/valhalla:3.5.1`, menyimpan tile di volume persisten `valhalla-data`, dan mengunduh ekstrak regional Jawa Barat `https://download.openstreetmap.fr/extracts/asia/indonesia/west_java-latest.osm.pbf` pada boot pertama (dapat di-override via `VALHALLA_TILE_URLS`).
3. Pantau kesiapan & uji rute Bandung (`motor_scooter`) dari jaringan privat:
   ```bash
   docker exec -i campusmart-valhalla-1 bash -s < scripts/valhalla-health.sh
   ```
4. **Jadwal pembaruan data OSM:** jalankan rebuild tile regional berkala (bulanan atau per semester) pada jam sepi menggunakan volume staging agar downtime minimal. Jangan commit file `*.osm.pbf` atau `valhalla_tiles/` ke Git (sudah di-ignore di `.gitignore`).

## 8. Checklist uji akhir (A8-02)

- [ ] Login Google di APK release (bukan debug).
- [ ] Onboarding sampai selesai, tutup app di tengah, lanjut lagi.
- [ ] Alarm bangun bunyi dengan app di-swipe dari recent apps.
- [ ] Alarm tetap ada setelah restart HP (`adb shell dumpsys alarm | grep campusmart`).
- [ ] Ganti zona waktu HP → jam alarm ikut menyesuaikan.
- [ ] Uji pagi berjalan, app ditutup 5 menit, buka lagi → stopwatch benar.
- [ ] Uji perjalanan tanpa sinyal → tersinkron saat online.
- [ ] Mode pesawat → Beranda tetap menampilkan rencana.
- [ ] Hapus akun → login lagi = user baru.
- [ ] HP Xiaomi/Oppo (kalau ada) dengan penghemat baterai default.
