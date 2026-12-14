# PROGRESS — CampuSmart

Centang task setelah AC terbukti. Tulis 1 baris catatan di bawahnya.

## Catatan Pengujian Perangkat

- Uji checklist rilis akhir (`A8-02`) di ≥2 perangkat Android fisik (termasuk Android 14+) tetap perlu dijalankan sebelum distribusi luas. Semua verifikasi otomatis backend, Android unit test/build/lint, dan Valhalla live routing sudah lulus.

## Task

### S0 — Fondasi
- [x] D0-01 Struktur repo
  - `.gitignore` memuat `.env`, `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, `google-services.json`, folder build.
- [x] B0-01 Proyek Laravel
  - Laravel 13.46 + Sanctum API; `lang/id/validation.php`; `GET /up` 200.
- [x] B0-02 Konfigurasi MariaDB
  - Dev MariaDB 11.4 di Docker; test PHPUnit memakai SQLite `:memory:`.
- [x] D0-02 Docker Compose backend
  - `docker compose up -d --build` jalan; nginx di `:8000`; migrasi sukses ke MariaDB.
- [x] B0-03 Skema database
  - Semua tabel sesuai ARCHITECTURE §2; `migrate:fresh` sukses di MariaDB dan SQLite.
- [x] B0-04 Model & relasi
  - 9 model + factory; `UserRelationsTest` lulus.
- [x] A0-01 Proyek Android
  - AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, Compose BOM 2024.12.01, minSdk 26/target 35; `assembleDebug` sukses.
- [x] A0-02 BuildConfig & network security
  - `API_BASE_URL`/`GOOGLE_WEB_CLIENT_ID` dari `local.properties`; release memakai `campusmart.releaseApiUrl`; cleartext hanya debug.
- [x] A0-03 Design system
  - `CsColors`, `CsType`, `CsShape`, `CsSpacing`, `CsTheme`; Plus Jakarta Sans 400–800 sebagai font resource.
- [x] A0-04 Komponen dasar
  - Semua komponen `Cs*` + Preview; tidak ada hex langsung di luar `Color.kt`.
- [x] A0-05 Kerangka app
  - `AppContainer`, `ApiResult`, `AuthInterceptor`, Room 9 entity, DataStore sesi, NavHost + 4 tab.

### S1 — Login Google
- [ ] D1-01 Google Cloud setup (manual oleh manusia, agent hanya menulis panduan)
  - Panduan ada di `docs/DEPLOY.md §4`. Nilai Web Client ID & Android SHA-1 belum diisi.
- [x] B1-01 GoogleTokenVerifier
  - `firebase/php-jwt` + JWKS cache; `GoogleTokenVerifierTest` lulus.
- [x] B1-02 `POST /api/auth/google`
  - User baru + data bawaan, login kedua tidak duplikat, domain ditolak 403, token invalid 401.
- [x] B1-03 `GET /api/me`, `POST /api/auth/logout`
  - `MeTest` lulus termasuk token lama 401 setelah logout.
- [x] A1-01 AuthRepository + Credential Manager
  - `GetSignInWithGoogleOption`, tangani cancel/no credential/network.
- [x] A1-02 LoginScreen
  - 3 Preview state; build lolos. Uji di HP belum.
- [x] A1-03 Start routing & logout
  - `MainActivity` memilih route dari token + onboarding step; tombol Keluar ada di tab Saya.

### S2 — Onboarding profil & alamat
- [x] B2-01 `PATCH /api/me` + `PATCH /api/me/onboarding`
  - Validasi Indonesia, timezone enum, aturan maju satu langkah, `done` butuh kelas.
- [x] B2-02 Places `GET` + `PUT /api/places/{kind}`
  - Upsert idempotent, kind salah 404, isolasi antar user.
- [x] B2-03 `GET /api/bootstrap`
  - Struktur JSON sesuai API.md; Feature test lulus.
- [x] A2-01 Room entities & BootstrapRepository
  - Bootstrap mengganti isi Room dalam satu transaksi; `MappersTest` lulus.
- [x] A2-02 Onboarding host + langkah 1 "Kenalan"
  - `CsStepProgress`, simpan profil + `PATCH onboarding`.
- [x] A2-03 Langkah 2 "Alamat"
  - Validasi minimal 5 karakter sebelum kirim.

### S3 — Jadwal kuliah
- [x] B3-01 CRUD class sessions + deteksi bentrok
  - SKS → jam selesai, bentrok menghasilkan `warnings`, akses user lain 404.
- [x] A3-01 ScheduleRepository + ScheduleScreen
  - Strip 7 hari, hari kosong redup, kelas pertama dibingkai.
- [x] A3-02 ClassEditSheet (tambah/edit/hapus)
  - Bottom sheet + konfirmasi hapus; data Room ikut berubah.
- [x] A3-03 Onboarding langkah 3
  - Memakai ulang daftar + sheet; lanjut butuh minimal 1 kelas.

### S4 — Rutinitas, perjalanan, mesin waktu
- [x] B4-01 Routine activities API
  - Mode/menit, maksimal 6 aktivitas, bawaan tidak bisa dihapus.
- [x] B4-02 Commute options API + settings API
  - Tepat 1 primary; batas settings divalidasi.
- [x] A4-01 Domain model + Estimator (TDD)
  - `EstimatorTest` lulus semua kasus tabel.
- [x] A4-02 PlanCalculator (TDD)
  - `PlanCalculatorTest` lulus termasuk lewat tengah malam dan skip date.
- [x] A4-03 RoutineScreen
  - Aktivitas, perjalanan, buffer; riwayat uji per subjek.
- [x] A4-04 Onboarding langkah 4 & 5
  - Memakai ulang komponen rutinitas dan perjalanan.
- [x] A4-05 `CsSkyPlan` + HomeScreen versi 1
  - 5 pita langit, penanda sekarang, preview hari normal/kosong.
- [x] A4-06 Onboarding langkah 6 "Rencana pagimu"
  - Rencana + insight + tombol "Aktifkan alarm".

### S5 — Mode Uji
- [x] B5-01 Trials API (batch idempotent)
  - Batch 3 → saved 3, ulang → duplicates, durasi 30 detik discarded, subjek asing rejected.
- [x] A5-01 Timer engine
  - `started_at` di Room; notifikasi chronometer + aksi Selesai.
- [x] A5-02 TrialSyncWorker
  - Unique work `trial-sync`, network constraint, tandai SYNCED/hapus rejected.
- [x] A5-03 MorningTrialScreen
  - Stopwatch 84sp, antrean mode Uji, konfirmasi > 2× estimasi.
- [x] A5-04 CommuteTrialScreen + tombol "Saya berangkat"
  - Uji moda utama; estimasi perjalanan ikut berubah.
- [x] A5-05 TrialHistorySheet
  - 20 uji terakhir, buang/hapus, estimasi dihitung ulang.

### S6 — Alarm
- [x] A6-01 Izin & channel
  - Channel `alarm`/`reminder`/`trial`; cek notifikasi, exact alarm, full-screen intent; banner di Beranda.
- [x] A6-02 AlarmScheduler
  - Hitung dari Room → `PlanCalculator` → `AlarmPlanner`; pasang maksimal satu per tipe; fallback `setAndAllowWhileIdle`.
- [x] A6-03 AlarmReceiver + AlarmActivity
  - Full-screen intent, suara alarm + getar, Matikan/Tunda 5 menit, auto-stop 5 menit. Tombol debug 1 menit ada.
- [x] A6-04 BootReceiver & perubahan waktu
  - BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED, izin exact alarm berubah.
- [x] A6-05 Skip date ("Lewati alarm besok")
  - Backend `SkipDateController` + toggle Beranda; reschedule dipanggil.
- [x] A6-06 AlarmHelpScreen
  - Panduan Xiaomi/Oppo-Realme-Vivo/Samsung/Huawei + buka pengaturan baterai.

### S7 — Insight, pengaturan, akun
- [x] A7-01 InsightEngine (TDD)
  - `InsightEngineTest` lulus: prioritas, urutan, maksimal 3.
- [x] A7-02 Home final
  - Banner izin/offline, chip akurasi, 2 tombol, insight, empty state.
- [x] A7-03 Saya / Pengaturan
  - Edit profil, alamat, zona waktu, buffer, toggle alarm, Keluar.
- [x] B7-01 + A7-04 Hapus akun
  - Backend: `confirm` salah 422, benar menghapus semua tabel; Android dialog ketik HAPUS.
- [x] B7-02 Halaman publik `/privacy` & `/delete-account`
  - Blade Bahasa Indonesia tanpa login.

### S8 — Rilis
- [x] D8-01 Hardening backend
  - Image `APP_ENV=production`/`APP_DEBUG=false`, entrypoint `config:cache` + `route:cache` untuk non-local, rate limit aktif, test log tidak memuat `id_token`.
- [x] D8-02 Backup DB
  - `scripts/backup.sh` (mariadb-dump via docker compose, gzip, simpan 7 hari).
- [x] A8-01 Signing & build release
  - `assembleRelease` menghasilkan `app-release.apk` bertanda tangan; R8 + shrinkResources aktif; SHA-1 release `538f9b5f10b4b18b6162ac157397955bff5666e4`. Login Google di APK release belum diuji karena Client ID kosong.
- [ ] D8-03 (opsional) GitHub Actions build APK
- [ ] A8-02 Uji akhir
  - Butuh ≥2 HP fisik (salah satunya Android 14+); belum tersedia di mesin ini.

### V2 — Katalog Universitas & Lokasi
- [x] V2-UNI-01 Audit dan siapkan katalog universitas resmi
  - Audit 2 XLSX resmi Kemdiktisaintek (`perguruan-tinggi.xlsx` 4.303 baris + `perguruan-tinggi-terakreditasi.xlsx` 3.568 baris); migrasi `universities` & `university_campuses`, model/factory, `SpreadsheetReader` (XLSX/CSV native PHP tanpa dependency baru), `UniversityCatalogImporter`, command `php artisan catalog:import-universities` (`--dry-run`, `--accreditation`), 10 Feature tests lulus, import live ke MariaDB idempotent (4.303 PT, 3.568 terakreditasi, 0 kampus fiktif).
- [x] V2-UNI-02 University search API
  - `GET /api/universities` (paginated SQL search, normalisasi sama dengan importer, ranking deterministik exact NPSN → exact/prefix/partial nama → wilayah, filter `province`/`type`, `per_page` 1..50), `GET /api/universities/{university}`, `GET /api/universities/{university}/campuses` di bawah `auth:sanctum` + `throttle:120,1`; `UniversitySearchApiTest` (10 test) lulus; MariaDB utuh (4.303 PT, 3.568 terakreditasi, 0 kampus).
- [x] V2-UNI-03 Link profile ke katalog & Android search picker
  - `profiles.university_id` FK reversible + nama kanonik server-side; `UniversityRepository` + `UniversityPickerField` (autocomplete nama/NPSN, debounce, pagination, loading/empty/error, fallback manual) di Onboarding & Settings.
- [x] V2-MAP-01 MapLibre & OpenFreeMap map surface
  - MapLibre Native Android 11.13.5, `LocationConfig.MAP_STYLE_URL` terpusat (`https://tiles.openfreemap.org/styles/liberty`), atribusi OSM/OpenFreeMap permanen, lifecycle-safe `MapLocationPickerDialog`, fallback manual bila peta gagal.
- [x] V2-MAP-02 Persist koordinat places end-to-end
  - Backend `places` + `coordinate_source`/`university_id`/`university_campus_id` (validasi pasangan lat/lng, anti koordinat palsu); Room v2 non-destructive `MIGRATION_1_2` + `RoomMigrationTest`; picker lokasi dipakai ulang di Onboarding & Settings + `ACCESS_COARSE_LOCATION` just-in-time.
- [x] V2-GEO-01 Adapter geocoding opsional Photon
  - Interface `GeocodingProvider` + `PhotonGeocodingProvider` (explicit search & reverse, cache memori, throttle ≥1,1 dtk, tanpa log alamat, fallback manual); diuji dengan `MockWebServer` (`PhotonGeocodingProviderTest`).
- [x] V2-TIME-01 Perbaikan Alarm Skip Besok, Hapus Kelas & Format Jam M3 TimePicker
  - Fix `HomeViewModel.toggleSkipTomorrow()` (`plusDays(1)` sesuai timezone user) & timezone backend `SkipDateController`/`BootstrapController`; fix bug `safeApiCall()` 204 No Content; dialog hapus kelas menunggu konfirmasi server; `ClockFormatter` 24h/12h/sistem + Material 3 `TimePicker`.
- [x] V2-HABIT-01 Morning Habit Tracker & Wake-up Feedback
  - Tabel `morning_habits`, `morning_habit_logs`, `wakeup_feedbacks` & API terpisah dari `routine_activities`/`PlanCalculator`; UI checklist, streak, statistik 7 hari, dan Wake-up Feedback di `RoutineScreen` & ringkasan `HomeScreen`.
- [x] V2-QA-01 Integration QA & dokumentasi
  - Backend: 82 passed (502 assertions) + Pint 118 files PASS + MariaDB utuh (4.303 PT, 3.568 terakreditasi, 0 kampus fiktif); Android: 47 unit tests passed (0 failures) + `assembleDebug` + `lintDebug` lulus; dokumentasi diperbarui.

### V2 Route — Rute, Navigasi Visual & ETA Pribadi
- [x] V2-ROUTE-01 Peningkatan kualitas GPS Android
  - Tambah `ACCESS_FINE_LOCATION` berdampingan dengan `ACCESS_COARSE_LOCATION` (tanpa `ACCESS_BACKGROUND_LOCATION`), `LocationFix` bertipe + `LocationQualityEvaluator` (gerbang validitas/null-island/usia/akurasi/kecepatan tepercaya), `DeviceLocationHelper.fetchBestFix` & `observeNavigationFixes`; `LocationQualityEvaluatorTest` lulus.
- [x] V2-ROUTE-02 Manifest Docker Valhalla self-hosted & live tile Jawa Barat
  - Tambah `compose.valhalla.yaml` (image terpin `ghcr.io/gis-ops/docker-valhalla/valhalla:3.5.1`, jaringan privat tanpa port publik, volume persisten `valhalla-data`, ekstrak resmi Jawa Barat `west_java-latest.osm.pbf` ~331 MB, healthcheck `/status`) dan `scripts/valhalla-health.sh`. Container `campusmart-valhalla-1` berjalan `healthy` (73 tile, `1.515.969` node, `3.663.216` directed edge, disk kosong sisa `13 GB`) dan terverifikasi untuk rute nyata Bandung (ITB Dago → UIN SGD Cibiru) pada seluruh 4 moda (`motorcycle`/`motor_scooter` 3 rute 16,7 km 25 mnt, `car`/`auto` 16,4 km 18 mnt, `bicycle` 3 rute 17,1 km, `walking`/`pedestrian` 3 rute 14,6 km).
- [x] V2-ROUTE-03 Gateway routing backend (`POST /api/routes/plan`)
  - Tambah `config/services.php` (`valhalla`), `ValhallaClient`, `RoutePlanningService`, `RouteFingerprint`, `RouteController` (`auth:sanctum`, `throttle:30,1`), mapping `motorcycle → motor_scooter`, `car → auto`, `bicycle → bicycle`, `walking → pedestrian` tanpa fallback diam-diam motor→mobil, penanganan 503 aman & nol log koordinat; `RoutePlanningAndTripTest` lulus.
- [x] V2-ROUTE-04 Menu Rute Android & preview rute di MapLibre
  - Tambah tab **Rute** (`RouteScreen`, `RouteViewModel`, `RouteRepository`), pemilih asal/tujuan (saved places, GPS, map picker, swap), 4 moda + Material 3 `TimePicker` jam berangkat, render `polyline6` asli via MapLibre `GeoJsonSource`/`LineLayer` + `CircleLayer` marker, jarak/durasi/jam tiba/kecepatan rata-rata estimasi, badge tol/jalan utama/feri, label sumber estimasi jujur, dan atribusi OSM/OpenFreeMap permanen.
- [x] V2-ROUTE-05 Navigasi visual turn-by-turn
  - Tambah `NavigationForegroundService` (`foregroundServiceType="location"`, notifikasi persisten + aksi "Akhiri navigasi"), `Polyline6Decoder`, `NavigationEngine` (progres manuver via shape index, kecepatan GPS hanya tampil bila akurat, histeresis off-route ≥3 fix akurat, deteksi tiba, reroute terkonsolidasi); `Polyline6AndNavigationEngineTest` lulus.
- [x] V2-ROUTE-06 Riwayat perjalanan opt-in & ETA pribadi
  - Tambah migrasi reversible `route_trips` & `user_settings.route_history_opt_in`, `RouteTripController` (`/api/route-trips*`), `PersonalRouteEtaEstimator` (median + P80 dengan ambang minimal 5 sampel opt-in valid, kembali ke baseline saat dihapus), toggle opt-in di Settings, dialog persetujuan akhir navigasi, dan dialog Riwayat (hapus satu/semua).
- [x] V2-ROUTE-07 Integrasi estimasi rute ke PlanCalculator & AlarmScheduler
  - Room naik ke versi 3 lewat `MIGRATION_2_3` non-destruktif (`settings.routeHistoryOptIn` + tabel `route_estimates`); `RouteCommuteResolver` memasok `ROUTE_HISTORICAL` (P80) atau `ROUTE_BASELINE` segar ke `AlarmScheduler` dan `HomeViewModel` tanpa menggandakan `trafficBuffer` dan fallback identik ke manual/uji saat koordinat kosong/TTL habis; `RouteCommuteResolverTest` & `RoomMigrationTest` v2→v3 lulus.
- [x] V2-ROUTE-08 Verifikasi end-to-end & pembaruan dokumentasi
  - Backend: 89 passed (592 assertions) + Pint 130 files PASS + Compose config valid + MariaDB utuh; Android: 60 passed (13 suites, 0 failures) + `assembleDebug` + `lintDebug` lulus; dokumentasi diperbarui.

### V2.5 — Unified Auth, Android Performance & Web Platform (Laravel Rust)
- [x] AUTH-EMAIL Email/Password registration & login (`https://campusmart.reezakim.my.id`)
  - Backend: migrasi reversible `2026_12_14_030001_add_password_auth_to_users_table.php` (sudah dimigrasi di MariaDB), `POST /api/auth/register` & `POST /api/auth/login` (`throttle:10,1`), auto-link email Google ke akun yang ada, token prefix `android:`/`web:`; `EmailPasswordAuthTest` lulus. Android: `LoginScreen` mendukung tab Masuk/Daftar email+password berdampingan dengan tombol Google Sign-In; `android/local.properties` diarahkan ke `https://campusmart.reezakim.my.id/`.
- [x] AND-PERF-00..07 Optimasi performa Android (target Infinix Note 12 2023)
  - Hapus `runBlocking` pada startup `SessionStore` (diganti gerbang kesiapan async `ready` + `ensureLoaded()` di `MainActivity` & `AlarmScheduler`); `HomeViewModel` menggabungkan Flow + memindahkan kalkulasi berat ke `Dispatchers.Default` (`mapLatest`); `TrialViewModel` memakai `flatMapLatest` ticker berbasis timestamp (nol wakeup saat idle); anti double-`onDestroy` MapLibre di `MapLocationPickerDialog` & `RouteScreen`; `key`/`contentType` eksplisit di `HomeScreen`; fixture golden lintas-platform `docs/performance/planner_golden_fixtures.json` & laporan `docs/performance/ANDROID_PERFORMANCE_REPORT.md`. `app-debug.apk` = 68 MB vs `app-release.apk` (R8 + shrinkResources) = 50 MB (−26,5%). *Catatan jujur: profiling runtime pada perangkat fisik Infinix Note 12 2023 masih tertunda karena perangkat fisik tidak terhubung ke mesin build.*
- [x] WEB-RUST-001..005 Platform Web Laravel Rust + Inertia + Vue 3 + BFF
  - Aplikasi `web-rust/` berbasis `laravel-rust = "=0.3.0"` (Rust 1.100.1) + Inertia + Vue 3 + TypeScript + Tailwind CSS v4 + MapLibre GL JS; murni Web + BFF ke Laravel PHP 13 API (`CAMPUSMART_API_BASE_URL`, nol akses/duplikasi tabel bisnis MariaDB); Sanctum bearer token disimpan ketat di server-side encrypted session (`HttpOnly`, `SameSite=Lax`, rotasi saat login, invalidasi saat logout, nol kebocoran ke HTML/JS/props/log); paritas fitur lengkap (Login/Daftar Email+Google GIS, Onboarding 6 langkah, Dashboard + `SkyPlan` teruji golden fixture Kotlin/Rust, Jadwal + bentrok + hapus server-first, Rutinitas + Perjalanan + Stopwatch Uji + Habit Tracker + Wake-up Feedback, University Picker + MapPinPicker OpenFreeMap + Photon server-side cache/throttle, Rute & Navigasi browser + Riwayat, Alarm Planner dengan catatan jujur batasan browser, Pengaturan + Hapus Akun `HAPUS`).
- [x] WEB-05.2 Gateway produksi terpadu & deploy 1-klik (`https://campusmart.reezakim.my.id`)
  - Tambah `web-rust/Dockerfile` (multi-stage Node 22 + Rust release + Debian runtime), `docker/nginx/prod.conf` (DNS dinamis `127.0.0.11`; `/api/*`, `/privacy`, `/delete-account`, `/up` → PHP; `/` → `web-rust`), `compose.web.yaml`, `compose.tunnel.yaml`, pembaruan `compose.prod.yaml` & `.env.example`, serta `scripts/deploy-prod.sh` (1-klik `--init-env`, auto `APP_KEY` PHP+Rust, sinkron env, backup pre-deploy, build/up, migrate/cache, smoke check).

## Verifikasi terakhir

- **Laravel PHP API + MariaDB + Valhalla:**
  - `docker compose exec -T app php artisan test --compact` → **95 passed (626 assertions, SQLite `:memory:`)**; `./vendor/bin/pint --test` → **134 files PASS**.
  - MariaDB live: `universities` = **4.303**, terakreditasi (`accreditation_status`) = **3.568**, `university_campuses` = **0**, migrasi `password` auth aktif, nol sisa user smoke test.
  - Valhalla live (`campusmart-valhalla-1`, jaringan privat `8002/tcp`): `healthy` (`v3.5.1`, Jawa Barat 73 tile, `1.515.969` node, `3.663.216` edge).
- **Android:**
  - `./gradlew testDebugUnitTest` → **62 passed (14 suites, 0 failures)** termasuk `PerformanceHardeningTest`, `RoomMigrationTest` (v1→v2→v3), `ScheduleDeletion` 204, `RouteCommuteResolver`, `Polyline6AndNavigationEngine`, `LocationQualityEvaluator`, `Photon`, `UniversityRepository`, `PlanCalculator`, `Estimator`, `InsightEngine`.
  - `./gradlew assembleDebug assembleRelease lintDebug` → **BUILD SUCCESSFUL** (`lintDebug` & `lintVitalRelease` 0 error; `app-debug.apk` = 68 MB, `app-release.apk` R8 = 50 MB). *Profiling fisik Infinix Note 12 2023 belum dijalankan.*
- **Web Rust (`web-rust/`):**
  - Rust: `cargo fmt --all -- --check` **PASS**, `cargo test` **3/3 PASS** (termasuk golden fixture parity Kotlin/Rust, anti-SSRF, mapping status HTTP), `cargo clippy --all-targets -- -D warnings` **PASS (0 warnings)**.
  - Frontend: `npm run typecheck` (`vue-tsc --noEmit`) **PASS (0 error)**, `npm run build` (`vite build`) **PASS** (`2.269 modules`).
  - Live Docker E2E (`campusmart-web-rust-1` healthy di `127.0.0.1:8085`): 10/10 smoke test lulus — `/web-health` 200, `/login` Inertia `Auth/Login` + aset Vite CSS/JS 200, `POST /auth/login` tanpa CSRF ditolak 403, register & login menghasilkan cookie `HttpOnly` + `SameSite=Lax` tanpa bocor token, `/app/onboarding` 200, `/bff/universities?q=Bandung` 200 (141 hasil MariaDB), `/bff/routes/plan` `motorcycle` 200 (3 rute Valhalla Jawa Barat, 16.716 m, 1.514 dtk, `polyline6` 2.310 karakter), `DELETE /bff/me` 200, `/bff/bootstrap` pasca-hapus 401, log bersih dari password/bearer.
  - Compose & Deploy: `bash -n scripts/deploy-prod.sh` **PASS**; seluruh kombinasi overlay (`dev+web`, `prod+web+valhalla`, `prod+web+valhalla+tunnel`) lulus `docker compose ... config`.
