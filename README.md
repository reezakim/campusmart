# CampuSmart

> **Bangun tanpa panik.** Asisten rutinitas pagi, alarm kelas otomatis, peta lokasi kampus gratis, dan navigasi rute dengan ETA pribadi untuk mahasiswa.

CampuSmart menghitung **jam bangun** dan **jam berangkat** secara otomatis berdasarkan **kelas pertama setiap hari**, durasi rutinitas pagi (manual atau diukur dengan **Mode Uji**), estimasi perjalanan dari **Valhalla self-hosted**, serta histori perjalanan pribadi pengguna — lalu memasang **alarm native Android** yang tetap berbunyi walau aplikasi ditutup atau ponsel di-restart.

---

## Fitur Utama

### 1. Rencana Pagi & Alarm Otomatis (v1)
- **Login Google (Credential Manager + Sanctum):** akun tersinkron ke server, pindah HP data tetap aman.
- **Onboarding Terpandu 6 Langkah:** profil, alamat, jadwal kuliah, rutinitas pagi, moda perjalanan, hingga aktivasi alarm.
- **Jadwal Kuliah & Deteksi Bentrok:** hari ISO (1=Senin…7=Minggu), hitung jam selesai otomatis dari SKS, peringatan bentrok tanpa memblokir, dan input jam dengan **Material 3 Time Picker** (mendukung format **24 jam / 12 jam / ikuti sistem**).
- **Mode Uji (Stopwatch Real-Time):** ukur durasi mandi, sarapan, bersiap, dan perjalanan dengan notifikasi *chronometer*; akurat secara statistik (median 5 data terakhir) setelah ≥3 uji, tetap tercatat saat offline lewat *Room outbox + WorkManager*.
- **Alarm Android Tahan Banting:** `AlarmManager.setAlarmClock()`, full-screen intent di atas layar kunci, tunda maks 2×, *BootReceiver* (tahan restart & ganti zona waktu), fitur **Lewati alarm besok** sesuai timezone user, serta panduan baterai per merek HP.
- **Insight Berbasis Aturan:** rekomendasi prioritas tanpa AI/chatbot (hari terberat, perbandingan durasi uji vs perkiraan, hari kosong).

### 2. Katalog Universitas, Peta Gratis & Morning Habit Tracker (v2)
- **Katalog Universitas Resmi:** 4.303 perguruan tinggi & 3.568 data akreditasi (Kemdiktisaintek/PDDikti), autocomplete nama & NPSN dengan pagination dan fallback input manual.
- **Peta & Geocoding Open-Source (Nol Biaya Google Billing):**
  - Peta interaktif **MapLibre Native Android** + tile **OpenFreeMap** + atribusi permanen **OpenStreetMap**.
  - Pencarian alamat & reverse geocoding opsional via **Photon** (explicit trigger, cache memori, throttle, fallback pin manual).
  - Persistensi koordinat rumah/kos dan lokasi kampus personal tanpa memalsukan data kampus terverifikasi.
- **Morning Habit Tracker & Wake-up Feedback:** terpisah dari kalkulasi alarm, dilengkapi checklist harian, streak, statistik 7 hari, dan pencatatan selisih jam bangun aktual vs target.

### 3. Rute, Navigasi Visual Turn-by-Turn & ETA Pribadi (v2 Route)
- **Self-Hosted Valhalla Routing Gateway:** berjalan privat di belakang Laravel (`POST /api/routes/plan`), mendukung 4 moda tanpa fallback diam-diam motor→mobil:
  - `motorcycle` → `motor_scooter`
  - `car` → `auto`
  - `bicycle` → `bicycle`
  - `walking` → `pedestrian`
- **Tab Rute & Preview Polyline6:** menggambar jalur jalan asli (utama + alternatif) di MapLibre, jarak, durasi, estimasi tiba, **kecepatan rata-rata estimasi**, badge tol/jalan utama/feri, dan label sumber estimasi yang jujur (`Estimasi rute` vs `Riwayat rute (N)`, tanpa klaim *live traffic*).
- **Navigasi Visual Turn-by-Turn:** `NavigationForegroundService` (`foregroundServiceType="location"`) dengan notifikasi persisten & tombol **Akhiri navigasi**, gerbang kualitas GPS (`ACCESS_FINE_LOCATION` foreground just-in-time, tanpa *background location*), kecepatan GPS hanya tampil bila akurat, dan histeresis off-route (≥3 fix GPS akurat sebelum reroute).
- **Riwayat Perjalanan Opt-In & Integrasi Alarm:** tabel terpisah `route_trips` (hanya menyimpan ringkasan durasi/jarak tanpa jejak GPS mentah), estimator ETA pribadi (median & P80 setelah ≥5 sampel valid), terintegrasi ke `PlanCalculator` & `AlarmScheduler` dengan TTL expiry dan fallback aman ke manual/uji.

---

## Tech Stack

| Layer | Teknologi |
|---|---|
| **Android App** | Kotlin, Jetpack Compose, Material 3, MVVM (`AppContainer`), Room (v3, migrasi non-destruktif), DataStore (async non-blocking startup), Retrofit + OkHttp + `kotlinx.serialization`, WorkManager, Email/Password + Google Credential Manager |
| **Web Platform (`web-rust/`)** | **Laravel Rust `0.3.0`** (Tokio + Axum, Web + BFF), **Inertia.js**, **Vue 3** (Composition API), **TypeScript**, **Tailwind CSS v4**, **MapLibre GL JS**, server-side encrypted sessions (Sanctum token never exposed to browser) |
| **Maps & Geocoding** | MapLibre Native Android `11.13.5` / MapLibre GL JS `5.1`, OpenFreeMap (`liberty` style), OpenStreetMap data, Photon geocoder (cached & throttled) |
| **Routing Engine** | Self-hosted **Valhalla `3.5.1`** (Docker privat, ekstrak OSM Jawa Barat / dapat dikonfigurasi) |
| **Backend API** | Laravel 13 (PHP 8.4), Laravel Sanctum (canonical domain owner), `firebase/php-jwt` (Google JWKS verifier) |
| **Database** | MariaDB 11.4 LTS (produksi/dev), SQLite `:memory:` (PHPUnit) |
| **Deployment** | Docker Compose terpadu (`nginx` gateway + `php-fpm` + `web-rust` + `mariadb` + `valhalla` privat + opsional `cloudflared`), 1-klik `./scripts/deploy-prod.sh` |

---

## Struktur Repository

```text
campusmart/
├── android/                 # Aplikasi Android native (Kotlin + Jetpack Compose + Room)
├── backend/                 # API Laravel 13 + Sanctum + Routing Gateway + Importer Katalog PT
├── docker/                  # Dockerfile PHP 8.4, entrypoint produksi, konfigurasi Nginx
├── docs/                    # Dokumentasi lengkap (PRD, Arsitektur, API, Deploy, Specs V2)
├── scripts/                 # Script operasional: backup, restore, deploy-prod, valhalla-health
├── compose.yaml             # Stack Docker Compose dasar (app + web + db)
├── compose.prod.yaml        # Overlay produksi (image immutable, localhost-bound Nginx, rotasi log)
├── compose.valhalla.yaml    # Overlay routing engine Valhalla self-hosted (jaringan privat)
└── .env.example             # Template environment Docker Compose
```

---

## Quick Start

### 1. Development Lokal (Docker)
```bash
cp .env.example .env
cp backend/.env.example backend/.env
# Sesuaikan DB_PASSWORD, DB_ROOT_PASSWORD, dan GOOGLE_WEB_CLIENT_ID

docker compose up -d --build
docker compose exec app php artisan key:generate --force
docker compose exec app php artisan migrate --force
curl -i http://localhost:8000/up
```

Opsional — menyalakan routing engine **Valhalla** secara privat:
```bash
docker compose -f compose.yaml -f compose.valhalla.yaml up -d valhalla app
docker compose restart web
docker exec -i campusmart-valhalla-1 bash -s < scripts/valhalla-health.sh
```

### 2. Deploy ke Server Produksi (Ubuntu/Debian)
```bash
./scripts/deploy-prod.sh --init-env
# Edit .env dan backend/.env (pastikan APP_ENV=production, APP_DEBUG=false, APP_URL=https://...)

# Jika memigrasikan backup DB & tile Valhalla dari server dev:
./scripts/restore.sh backups/campusmart-db-<STAMP>.sql.gz \
  --valhalla backups/campusmart-valhalla-<STAMP>.tar.gz

# Build, migrasi, cache Laravel, restart Nginx, dan smoke check otomatis:
./scripts/deploy-prod.sh --with-valhalla
```
Detail lengkap konfigurasi HTTPS, backup harian, dan build APK release ada di [docs/DEPLOY.md](docs/DEPLOY.md).

### 3. Build & Test Android
Tambahkan `android/local.properties` (tidak di-commit ke Git):
```properties
sdk.dir=/path/to/android-sdk
api.baseUrl=https://domain-kamu.com/
google.webClientId=<WEB_CLIENT_ID>.apps.googleusercontent.com
```
Lalu jalankan:
```bash
cd android
./gradlew testDebugUnitTest assembleDebug lintDebug
```

---

## Verifikasi & Pengujian

- **Backend:** `docker compose exec -T app php artisan test` (89 Feature & Unit test) dan `./vendor/bin/pint --test` (130 file).
- **Android:** `./gradlew testDebugUnitTest` (60 unit test: Room migration v1→v2→v3, `LocationQualityEvaluator`, `Polyline6` & `NavigationEngine`, `RouteCommuteResolver`, `PhotonGeocodingProvider`, `ScheduleDeletion`, `AlarmPlanner`, `PlanCalculator`, `Estimator`, `InsightEngine`), `assembleDebug`, dan `lintDebug`.

---

## Dokumentasi

Lihat indeks lengkap di [docs/README.md](docs/README.md):
- [PRD](docs/PRD.md) — spesifikasi produk & rumus rencana pagi
- [ARCHITECTURE](docs/ARCHITECTURE.md) — arsitektur sistem, skema DB, Room, alarm, dan ekstensi V2
- [API](docs/API.md) — kontrak endpoint REST (Auth, Schedule, Routine, Trials, Universities, Habits, Routes & Trips)
- [DESIGN](docs/DESIGN.md) — sistem desain *Langit Subuh* & komponen Compose
- [DEPLOY](docs/DEPLOY.md) — panduan Docker produksi, Valhalla privat, Google OAuth, backup/restore, dan APK release
- [DECISIONS](docs/DECISIONS.md) — catatan keputusan arsitektur (ADR)
- [PROGRESS](docs/PROGRESS.md) & [SPRINT_PLAN](docs/SPRINT_PLAN.md) — status eksekusi & hasil verifikasi

---

## Atribusi & Privasi

- Data peta: **© OpenStreetMap contributors**, vector tiles oleh **OpenFreeMap / OpenMapTiles**, geocoding opsional oleh **Photon**, dan routing self-hosted oleh **Valhalla**.
- CampuSmart tidak menggunakan Google Maps SDK, Google Places, atau Google Directions berbayar, tidak meminta *background location*, dan tidak menyimpan jejak titik GPS mentah di server.
